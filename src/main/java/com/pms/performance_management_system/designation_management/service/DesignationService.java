package com.pms.performance_management_system.designation_management.service;

import com.pms.performance_management_system.designation_management.dto.DesignationOption;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DesignationService {

    private final DesignationRepository designations;

    @Transactional(readOnly = true)
    public List<DesignationOption> listActive(Long departmentId) {
        return designations.findByDepartment_IdAndActiveTrueOrderByName(departmentId)
                .stream()
                .map(d -> new DesignationOption(d.getId(), d.getName()))
                .toList();
    }
}