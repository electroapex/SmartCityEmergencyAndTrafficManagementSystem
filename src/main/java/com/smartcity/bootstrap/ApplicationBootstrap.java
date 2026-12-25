package com.smartcity.bootstrap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.RootCommand;
import com.smartcity.cli.SmartCityExceptionHandler;
import com.smartcity.cli.UsageExceptionHandler;
import com.smartcity.cli.formatters.ExecutionSummary;
import com.smartcity.cli.formatters.JsonFormatter;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.commands.ConsoleLauncher;
import com.smartcity.cli.commands.interactive.TuiApplication;
import com.smartcity.cli.commands.interactive.TuiContext;
import com.smartcity.cli.interactive.InteractivePrompt;
import com.smartcity.common.utilities.HumanReadable;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ConfigLoader;
import com.smartcity.persistence.backup.BackupService;
import com.smartcity.persistence.backup.RestoreService;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageInitializer;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.AmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.AreaRepository;
import com.smartcity.persistence.repositories.EmergencyRepository;
import com.smartcity.persistence.repositories.HospitalRepository;
import com.smartcity.persistence.repositories.HuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonAmbulanceJourneyRepository;
import com.smartcity.persistence.repositories.JsonAreaRepository;
import com.smartcity.persistence.repositories.JsonEmergencyRepository;
import com.smartcity.persistence.repositories.JsonHospitalRepository;
import com.smartcity.persistence.repositories.JsonHuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonPatientRepository;
import com.smartcity.persistence.repositories.JsonReroutingHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadHistoryRepository;
import com.smartcity.persistence.repositories.JsonRoadRepository;
import com.smartcity.persistence.repositories.JsonTrafficOptimizationRepository;
import com.smartcity.persistence.repositories.JsonTrafficSignalRepository;
import com.smartcity.persistence.repositories.PatientRepository;
import com.smartcity.persistence.repositories.ReroutingHistoryRepository;
import com.smartcity.persistence.repositories.RoadHistoryRepository;
import com.smartcity.persistence.repositories.RoadRepository;
import com.smartcity.persistence.repositories.TrafficOptimizationRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;
import com.smartcity.services.AmbulanceJourneyService;
import com.smartcity.services.DataExportService;
import com.smartcity.services.DashboardService;
import com.smartcity.services.EmergencyService;
import com.smartcity.services.EmergencyDispatchService;
import com.smartcity.services.HealthCheckService;
import com.smartcity.services.HuffmanService;
import com.smartcity.services.HospitalAdmissionService;
import com.smartcity.services.HospitalService;
import com.smartcity.services.PatientService;
import com.smartcity.services.RoadService;
import com.smartcity.services.RouteService;
import com.smartcity.services.SystemInfoService;
import com.smartcity.services.TrafficSignalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;

import java.util.Map;
import java.util.Objects;

/**
 * Composition root: loads configuration, builds the dependency container,
 * configures the Picocli command line, and owns shutdown.
 *
 * <p>Construct directly with {@link #ApplicationBootstrap(ApplicationConfig, Output)}
 * for embedding or tests; the no-argument constructor reads the process
 * environment.</p>
 */
public final class ApplicationBootstrap implements AutoCloseable {

    private final ApplicationConfig config;
    private final Output output;
    private final DependencyContainer container;
    private final CommandLine commandLine;
    private final Logger log;

    public ApplicationBootstrap() {
        this(environment());
    }

    private ApplicationBootstrap(ApplicationBootstrapEnvironment environment) {
        this(environment.config(), environment.output());
    }

    public ApplicationBootstrap(ApplicationConfig config, Output output) {
        this.config = Objects.requireNonNull(config, "config");
        this.output = Objects.requireNonNull(output, "output");
        configureLogging(config);
        this.log = LoggerFactory.getLogger(ApplicationBootstrap.class);

        this.container = new DependencyContainer();
        ObjectMapper mapper = JsonMapperFactory.create();

        container.registerSingleton(ApplicationConfig.class, config);
        container.registerSingleton(Output.class, output);
        container.registerSingleton(ObjectMapper.class, mapper);
        container.register(JsonFormatter.class, () -> new JsonFormatter(mapper));
        container.register(SystemInfoService.class, () -> new SystemInfoService(config));
        container.register(HealthCheckService.class, () -> new HealthCheckService(config));
        container.register(InteractivePrompt.class, InteractivePrompt::new);
        container.register(ConsoleLauncher.class, () -> () -> {
            TuiContext context = container.create(TuiContext.class);
            new TuiApplication(context).run();
            return ExitCodes.OK;
        });
        registerPersistence(mapper);
        container.resolve(StorageInitializer.class).initialize();

        RootCommand rootCommand = container.create(RootCommand.class);
        this.commandLine = createCommandLine(rootCommand);

        log.debug("Bootstrap complete: config={}, data={}", config.configDescription(), config.dataDirectory());
    }

    /**
     * Executes the CLI and returns the process exit code. The command line
     * handles usage and execution errors itself.
     */
    public int run(String[] args) {
        Objects.requireNonNull(args, "args");
        try {
            return commandLine.execute(args);
        } finally {
            output.out().flush();
            output.err().flush();
        }
    }

    public ApplicationConfig config() {
        return config;
    }

    private CommandLine createCommandLine(RootCommand rootCommand) {
        CommandLine cli = new CommandLine(rootCommand, new DependencyCommandFactory(container));
        cli.setOut(output.out());
        cli.setErr(output.err());
        cli.setColorScheme(TuiTheme.helpColorScheme(output.colorEnabled()));
        cli.setExecutionExceptionHandler(new SmartCityExceptionHandler(output));
        cli.setParameterExceptionHandler(new UsageExceptionHandler(output));
        cli.setCaseInsensitiveEnumValuesAllowed(true);
        cli.setUsageHelpAutoWidth(true);
        cli.setHelpFactory((commandSpec, colorScheme) -> {
            commandSpec.usageMessage()
                    .optionListHeading("%nOptions:%n")
                    .commandListHeading("%nCommands:%n")
                    .parameterListHeading("%nArguments:%n")
                    .requiredOptionMarker('*')
                    .sortOptions(false);
            return new CommandLine.Help(commandSpec, colorScheme);
        });
        cli.setExecutionStrategy(parseResult -> execute(parseResult, rootCommand));
        return cli;
    }

    private int execute(CommandLine.ParseResult parseResult, RootCommand rootCommand)
            throws CommandLine.ExecutionException {
        rootCommand.applyGlobalOptions();
        boolean informational = parseResult.isUsageHelpRequested() || parseResult.isVersionHelpRequested();
        long startedAt = System.nanoTime();
        int exitCode = new CommandLine.RunLast().execute(parseResult);
        if (output.verbose() && !informational) {
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L;
            output.summary(new ExecutionSummary(
                    executedCommand(parseResult).qualifiedName(),
                    exitCode == ExitCodes.OK ? "SUCCESS" : "FAILURE",
                    HumanReadable.duration(elapsedMillis),
                    Map.of("Exit code", Integer.toString(exitCode))));
        }
        return exitCode;
    }

    private static CommandLine.Model.CommandSpec executedCommand(CommandLine.ParseResult parseResult) {
        CommandLine.ParseResult current = parseResult;
        while (current.subcommand() != null) {
            current = current.subcommand();
        }
        return current.commandSpec();
    }

    @Override
    public void close() {
        log.debug("Shutting down application");
        container.close();
        output.out().flush();
        output.err().flush();
    }

    private void registerPersistence(ObjectMapper mapper) {
        container.register(StorageLayout.class, () -> StorageLayout.from(config));
        container.register(JsonFileStore.class, () -> new JsonFileStore(mapper));
        container.register(StorageInitializer.class, () -> new StorageInitializer(
                container.resolve(StorageLayout.class),
                container.resolve(JsonFileStore.class)));

        container.register(EmergencyRepository.class, () -> new JsonEmergencyRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(HospitalRepository.class, () -> new JsonHospitalRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(PatientRepository.class, () -> new JsonPatientRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(AreaRepository.class, () -> new JsonAreaRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(RoadRepository.class, () -> new JsonRoadRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(RoadHistoryRepository.class, () -> new JsonRoadHistoryRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(AmbulanceJourneyRepository.class, () -> new JsonAmbulanceJourneyRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(ReroutingHistoryRepository.class, () -> new JsonReroutingHistoryRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(HuffmanMessageRepository.class, () -> new JsonHuffmanMessageRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(TrafficSignalRepository.class, () -> new JsonTrafficSignalRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));
        container.register(TrafficOptimizationRepository.class, () -> new JsonTrafficOptimizationRepository(
                container.resolve(JsonFileStore.class), container.resolve(StorageLayout.class)));

        container.register(EmergencyService.class, () -> new EmergencyService(
                container.resolve(EmergencyRepository.class)));
        container.register(EmergencyDispatchService.class, () -> new EmergencyDispatchService(
                container.resolve(EmergencyService.class)));
        container.register(HospitalService.class, () -> new HospitalService(
                container.resolve(HospitalRepository.class),
                container.resolve(PatientRepository.class)));
        container.register(PatientService.class, () -> new PatientService(
                container.resolve(PatientRepository.class)));
        container.register(RoadService.class, () -> new RoadService(
                container.resolve(RoadRepository.class),
                container.resolve(AreaRepository.class),
                container.resolve(RoadHistoryRepository.class)));
        container.register(RouteService.class, () -> new RouteService(
                container.resolve(RoadService.class)));
        container.register(AmbulanceJourneyService.class, () -> new AmbulanceJourneyService(
                container.resolve(RoadService.class),
                container.resolve(RouteService.class),
                () -> container.resolve(EmergencyDispatchService.class),
                () -> container.resolve(HospitalService.class),
                container.resolve(AmbulanceJourneyRepository.class),
                container.resolve(ReroutingHistoryRepository.class)));
        container.register(HuffmanService.class, () -> new HuffmanService(
                container.resolve(HuffmanMessageRepository.class)));
        container.register(TrafficSignalService.class, () -> new TrafficSignalService(
                container.resolve(TrafficSignalRepository.class),
                container.resolve(TrafficOptimizationRepository.class)));
        container.register(DashboardService.class, () -> new DashboardService(
                container.resolve(EmergencyService.class),
                container.resolve(HospitalService.class),
                container.resolve(PatientService.class),
                container.resolve(RoadService.class),
                container.resolve(TrafficSignalService.class)));

        container.register(HospitalAdmissionService.class, () -> new HospitalAdmissionService(
                container.resolve(HospitalRepository.class),
                container.resolve(PatientRepository.class)));
        container.register(BackupService.class, () -> new BackupService(
                container.resolve(StorageLayout.class),
                container.resolve(JsonFileStore.class),
                container.resolve(StorageInitializer.class)));
        container.register(RestoreService.class, () -> new RestoreService(
                container.resolve(StorageLayout.class),
                container.resolve(BackupService.class),
                container.resolve(StorageInitializer.class)));
        container.register(DataExportService.class, () -> new DataExportService(
                container.resolve(JsonFileStore.class),
                container.resolve(EmergencyRepository.class),
                container.resolve(HospitalRepository.class),
                container.resolve(PatientRepository.class),
                container.resolve(RoadRepository.class),
                container.resolve(TrafficSignalRepository.class),
                container.resolve(AmbulanceJourneyRepository.class),
                container.resolve(ReroutingHistoryRepository.class),
                container.resolve(HuffmanMessageRepository.class)));
    }

    private static void configureLogging(ApplicationConfig config) {
        System.setProperty("smartcity.log.dir", config.logDirectory().toString());
        System.setProperty("smartcity.log.level", config.logLevel().name());
    }

    private static ApplicationBootstrapEnvironment environment() {
        ObjectMapper mapper = JsonMapperFactory.create();
        ApplicationConfig config = new ConfigLoader(mapper).load();
        return new ApplicationBootstrapEnvironment(config, Output.system(config));
    }

    private record ApplicationBootstrapEnvironment(ApplicationConfig config, Output output) {
    }
}
