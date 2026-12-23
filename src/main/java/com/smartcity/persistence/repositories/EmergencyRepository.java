package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;

import java.util.List;

/**
 * Persistence contract for emergency calls.
 */
public interface EmergencyRepository extends Repository<EmergencyCall, String> {

    List<EmergencyCall> findByStatus(EmergencyStatus status);

    List<EmergencyCall> findByPriority(EmergencyPriority priority);
}
