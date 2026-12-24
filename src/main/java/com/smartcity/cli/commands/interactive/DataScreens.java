package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.persistence.ExportResult;
import com.smartcity.persistence.backup.BackupResult;
import com.smartcity.persistence.backup.RestoreResult;

import java.nio.file.Path;
import java.util.List;

/**
 * Data Management screens: backup, restore and export.
 */
public final class DataScreens {

    private DataScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("Data Management", List.of(
                MenuItem.of("Create Backup", "Create a timestamped, checksum-verified backup of all data",
                        () -> ScreenResult.push(backupForm(context, style))),
                MenuItem.of("Restore Backup", "Validate a backup, create a safety copy and restore data",
                        () -> ScreenResult.push(restoreForm(context, style))),
                MenuItem.of("Export Data", "Export all repositories to one portable JSON document",
                        () -> ScreenResult.push(exportForm(context, style))),
                MenuItem.of("Back to Dashboard", "Return to the dashboard", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen backupForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.optional("label", "Backup Label"),
                new ChoiceField<>("compress", "Format", true,
                        List.of(false, true), compress -> compress ? "zip archive" : "directory"));

        return new FormScreen("Create Backup", fields, form -> {
            String label = form.text("label");
            BackupResult result = context.backups().createBackup(
                    label.isBlank() ? null : label,
                    form.choice("compress"));
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Backup Created",
                    "Backup completed successfully.",
                    List.of(
                            "Location: " + result.location(),
                            "Files: " + result.fileCount(),
                            "Size: " + TuiFormats.bytes(result.totalBytes()))));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen restoreForm(TuiContext context, TuiTheme style) {
        List<Path> backups = context.backups().listBackups();
        ChoiceField<Path> choice = new ChoiceField<>(
                "backup", "Backup", true, backups,
                path -> path.getFileName().toString());

        return new FormScreen("Restore Backup", List.of(choice), form -> {
            Path source = form.choice("backup");
            return ScreenResult.replace(new ConfirmationScreen(
                    "Confirm Restore",
                    List.of(
                            "Restore data from:",
                            "  " + source,
                            "",
                            "Active data will be replaced. A pre-restore safety backup is",
                            "created automatically before anything changes."),
                    "Restore",
                    "Cancel",
                    false,
                    () -> {
                        RestoreResult result = context.restores().restore(source, false);
                        return ScreenResult.replace(ScreenSupport.success(
                                style,
                                "Restore Completed",
                                "Active data was restored from the selected backup.",
                                List.of(
                                        "Source: " + result.source(),
                                        "Files restored: " + result.filesRestored(),
                                        "Safety backup: " + result.preRestoreBackup().orElse(null))));
                    },
                    ScreenResult::pop,
                    style));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen exportForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("output", "Output File"),
                new ChoiceField<>("overwrite", "Overwrite Existing", true,
                        List.of(false, true), overwrite -> overwrite ? "yes" : "no"));

        return new FormScreen("Export Data", fields, form -> {
            ExportResult result = context.exports().export(
                    Path.of(form.text("output")), form.choice("overwrite"));
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Data Exported",
                    "Export written successfully.",
                    List.of(
                            "File: " + result.outputFile(),
                            "Records: " + result.totalRecords(),
                            "Emergencies: " + result.emergencies(),
                            "Hospitals: " + result.hospitals(),
                            "Patients: " + result.patients(),
                            "Roads: " + result.roads(),
                            "Traffic signals: " + result.trafficSignals(),
                            "Ambulance journeys: " + result.ambulanceJourneys(),
                            "Rerouting events: " + result.reroutingEvents(),
                            "Huffman messages: " + result.huffmanMessages())));
        }, ScreenResult::pop, style);
    }
}
