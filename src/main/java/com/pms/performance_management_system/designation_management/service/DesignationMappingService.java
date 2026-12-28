
package com.pms.performance_management_system.designation_management.service;

import org.springframework.transaction.annotation.Isolation;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingRequest;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingResponse;
import com.pms.performance_management_system.designation_management.entity.Designation;
import com.pms.performance_management_system.designation_management.entity.DesignationCategory;
import com.pms.performance_management_system.designation_management.entity.DesignationKpi;
import com.pms.performance_management_system.designation_management.repository.DesignationCategoryRepository;
import com.pms.performance_management_system.designation_management.repository.DesignationKpiRepository;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import com.pms.performance_management_system.kpi_management.entity.Kpi;
import com.pms.performance_management_system.kpi_management.entity.KpiCategory;
import com.pms.performance_management_system.kpi_management.repository.KpiCategoryRepository;
import com.pms.performance_management_system.kpi_management.repository.KpiRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DesignationMappingService {

    private final DesignationRepository designationRepository;
    private final DepartmentRepository departmentRepository;
    private final KpiCategoryRepository categoryRepository;
    private final KpiRepository kpiRepository;
    private final DesignationCategoryRepository mappingRepository;
    private final DesignationKpiRepository mappingKpiRepository;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    // READ_COMMITTED: reads made after the row locks must see what the previous writer committed.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DesignationMappingResponse replaceMapping(
            Long designationId,
            DesignationMappingRequest request
    ) {
        validateSelections(request);

        Long departmentId = designationRepository.findDepartmentIdById(designationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Designation not found: " + designationId
                ));

        Department department = departmentRepository.findByIdForUpdate(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department not found: " + departmentId
                ));

        Designation designation = designationRepository.findByIdForUpdate(designationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Designation not found: " + designationId
                ));

        if (!department.isActive() || !designation.isActive()) {
            throw new BusinessRuleException(
                    "The department and designation must be active"
            );
        }

        validateCatalog(request, department.getId());

        if (request.version() == null) {
            designationRepository.bumpMappingVersion(designationId);
        } else if (designationRepository.bumpMappingVersion(designationId, request.version()) == 0) {
            throw new ConflictException("VERSION_CONFLICT",
                    "This mapping was changed by someone else. Reload and try again.");
        }
        List<DesignationCategory> existingCategories =
                mappingRepository.findAllByDesignationId(designationId);

        Map<Long, DesignationCategory> categoriesById = new HashMap<>();
        for (DesignationCategory category : existingCategories) {
            categoriesById.put(category.getCategoryId(), category);
            category.deactivate();
        }

        Map<Long, Map<Long, DesignationKpi>> kpisByMappingId = new HashMap<>();

        if (!existingCategories.isEmpty()) {
            List<Long> mappingIds = existingCategories.stream()
                    .map(DesignationCategory::getId)
                    .toList();

            for (DesignationKpi kpi :
                    mappingKpiRepository.findAllByDesignationCategoryIdIn(mappingIds)) {
                kpisByMappingId
                        .computeIfAbsent(
                                kpi.getDesignationCategoryId(),
                                ignored -> new HashMap<>()
                        )
                        .put(kpi.getKpiId(), kpi);
                kpi.deactivate();
            }
        }

        List<DesignationMappingResponse.CategoryMapping> response =
                new ArrayList<>();

        for (var selection : request.categories()) {
            DesignationCategory category = categoriesById.get(
                    selection.categoryId()
            );

            if (category == null) {
                category = mappingRepository.save(new DesignationCategory(
                        designationId,
                        department.getId(),
                        selection.categoryId(),
                        selection.weightage()
                ));
            } else {
                category.updateWeightage(selection.weightage());
                category.activate();
            }

            Map<Long, DesignationKpi> existingKpis = kpisByMappingId
                    .getOrDefault(category.getId(), Map.of());

            List<DesignationMappingResponse.KpiMapping> responseKpis =
                    new ArrayList<>();

            for (var selectedKpi : selection.kpis()) {
                DesignationKpi kpi = existingKpis.get(selectedKpi.kpiId());

                if (kpi == null) {
                    kpi = mappingKpiRepository.save(new DesignationKpi(
                            category.getId(),
                            selection.categoryId(),
                            selectedKpi.kpiId(),
                            selectedKpi.targetDescription()
                    ));
                } else {
                    kpi.updateTargetDescription(
                            selectedKpi.targetDescription()
                    );
                    kpi.activate();
                }

                responseKpis.add(new DesignationMappingResponse.KpiMapping(
                        kpi.getKpiId(),
                        kpi.getTargetDescription()
                ));
            }

            response.add(new DesignationMappingResponse.CategoryMapping(
                    category.getCategoryId(),
                    category.getWeightage(),
                    List.copyOf(responseKpis)
            ));
        }

        audit.record("DESIGNATION_MAPPING", designationId, "REPLACE", currentUser.userId(),
                "categories=" + request.categories().size());
        return new DesignationMappingResponse(
                designationId,
                department.getId(),
                List.copyOf(response),
                designationRepository.findMappingVersion(designationId)
        );
    }

    private void validateSelections(DesignationMappingRequest request) {
        BigDecimal total = BigDecimal.ZERO;
        Set<Long> categoryIds = new HashSet<>();

        for (var category : request.categories()) {
            if (!categoryIds.add(category.categoryId())) {
                throw new BusinessRuleException(
                        "Duplicate category: " + category.categoryId()
                );
            }

            total = total.add(category.weightage());

            Set<Long> kpiIds = new HashSet<>();
            for (var kpi : category.kpis()) {
                if (!kpiIds.add(kpi.kpiId())) {
                    throw new BusinessRuleException(
                            "Duplicate KPI: " + kpi.kpiId()
                    );
                }
            }
        }

        if (total.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw new BusinessRuleException(
                    "Category weightages must total exactly 100%"
            );
        }
    }

    private void validateCatalog(
            DesignationMappingRequest request,
            Long departmentId
    ) {
        // Validate all categories before locking any KPIs.
        List<Long> categoryIds = request.categories().stream()
                .map(DesignationMappingRequest.CategorySelection::categoryId)
                .sorted()
                .toList();

        for (Long categoryId : categoryIds) {
            KpiCategory category = categoryRepository
                    .findByIdForUpdate(categoryId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Category not found: " + categoryId
                    ));

            if (!category.isActive()
                    || !departmentId.equals(category.getDepartmentId())) {
                throw new BusinessRuleException(
                        "Category must be active and belong to the "
                                + "designation's department: " + categoryId
                );
            }
        }

        Map<Long, Long> expectedCategories = new HashMap<>();

        for (var category : request.categories()) {
            for (var kpi : category.kpis()) {
                if (expectedCategories.put(
                        kpi.kpiId(), category.categoryId()
                ) != null) {
                    throw new BusinessRuleException(
                            "Duplicate KPI: " + kpi.kpiId()
                    );
                }
            }
        }

        for (Long kpiId : expectedCategories.keySet().stream().sorted().toList()) {
            Kpi kpi = kpiRepository.findByIdForUpdate(kpiId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "KPI not found: " + kpiId
                    ));

            if (!kpi.isActive()
                    || !expectedCategories.get(kpiId).equals(kpi.getCategoryId())) {
                throw new BusinessRuleException(
                        "KPI must be active and belong to its selected category: "
                                + kpiId
                );
            }
        }
    }

    @Transactional(readOnly = true)
    public DesignationMappingResponse getMapping(Long designationId) {
        Designation designation = designationRepository.findById(designationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Designation not found: " + designationId
                ));

        List<DesignationCategory> categories =
                mappingRepository.findAllByDesignationId(designationId)
                        .stream()
                        .filter(DesignationCategory::isActive)
                        .sorted(java.util.Comparator.comparing(
                                DesignationCategory::getCategoryId
                        ))
                        .toList();

        Map<Long, List<DesignationMappingResponse.KpiMapping>> kpisByCategory =
                new HashMap<>();

        if (!categories.isEmpty()) {
            List<Long> mappingIds = categories.stream()
                    .map(DesignationCategory::getId)
                    .toList();

            mappingKpiRepository.findAllByDesignationCategoryIdIn(mappingIds)
                    .stream()
                    .filter(DesignationKpi::isActive)
                    .sorted(java.util.Comparator.comparing(
                            DesignationKpi::getKpiId
                    ))
                    .forEach(kpi -> kpisByCategory
                            .computeIfAbsent(
                                    kpi.getDesignationCategoryId(),
                                    ignored -> new ArrayList<>()
                            )
                            .add(new DesignationMappingResponse.KpiMapping(
                                    kpi.getKpiId(),
                                    kpi.getTargetDescription()
                            )));
        }

        List<DesignationMappingResponse.CategoryMapping> mappings =
                categories.stream()
                        .map(category -> new DesignationMappingResponse.CategoryMapping(
                                category.getCategoryId(),
                                category.getWeightage(),
                                List.copyOf(kpisByCategory.getOrDefault(
                                        category.getId(), List.of()
                                ))
                        ))
                        .toList();

        return new DesignationMappingResponse(
                designationId,
                designation.getDepartment().getId(),
                mappings,
                designationRepository.findMappingVersion(designationId)
        );
    }
}
