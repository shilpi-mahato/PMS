
package com.pms.performance_management_system.designation_management;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.designation_management.dto.DesignationMappingRequest;
import com.pms.performance_management_system.designation_management.entity.Designation;
import com.pms.performance_management_system.designation_management.entity.DesignationCategory;
import com.pms.performance_management_system.designation_management.entity.DesignationKpi;
import com.pms.performance_management_system.designation_management.repository.DesignationCategoryRepository;
import com.pms.performance_management_system.designation_management.repository.DesignationKpiRepository;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import com.pms.performance_management_system.designation_management.service.DesignationMappingService;
import com.pms.performance_management_system.kpi_management.entity.Kpi;
import com.pms.performance_management_system.kpi_management.entity.KpiCategory;
import com.pms.performance_management_system.kpi_management.repository.KpiCategoryRepository;
import com.pms.performance_management_system.kpi_management.repository.KpiRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DesignationMappingServiceTest {

    private static final Long DESIGNATION_ID = 1L;
    private static final Long DEPARTMENT_ID = 2L;
    private static final Long CATEGORY_ID = 3L;
    private static final Long KPI_ID = 4L;
    private static final Long MAPPING_ID = 5L;

    @Mock
    private DesignationRepository designationRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private KpiCategoryRepository categoryRepository;

    @Mock
    private KpiRepository kpiRepository;

    @Mock
    private DesignationCategoryRepository mappingRepository;

    @Mock
    private DesignationKpiRepository mappingKpiRepository;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private AuditLog audit;

    @InjectMocks
    private DesignationMappingService service;

    @Mock
    private Designation designation;

    @Mock
    private Department department;

    private DesignationMappingRequest request(String weight) {
        return new DesignationMappingRequest(List.of(
                new DesignationMappingRequest.CategorySelection(
                        CATEGORY_ID,
                        new BigDecimal(weight),
                        List.of(new DesignationMappingRequest.KpiSelection(
                                KPI_ID, "Complete assigned work"
                        ))
                )
        ));
    }

    private void stubDesignation() {
        when(designationRepository.findDepartmentIdById(DESIGNATION_ID))
                .thenReturn(Optional.of(DEPARTMENT_ID));
    }

    private void stubActiveCatalog() {
        stubDesignation();

        when(departmentRepository.findByIdForUpdate(DEPARTMENT_ID))
                .thenReturn(Optional.of(department));

        when(designationRepository.findByIdForUpdate(DESIGNATION_ID))
                .thenReturn(Optional.of(designation));

        when(department.isActive()).thenReturn(true);
        when(department.getId()).thenReturn(DEPARTMENT_ID);
        when(designation.isActive()).thenReturn(true);

        KpiCategory category = mock(KpiCategory.class);

        when(categoryRepository.findByIdForUpdate(CATEGORY_ID))
                .thenReturn(Optional.of(category));

        when(category.isActive()).thenReturn(true);
        when(category.getDepartmentId()).thenReturn(DEPARTMENT_ID);

        Kpi kpi = mock(Kpi.class);

        when(kpiRepository.findByIdForUpdate(KPI_ID))
                .thenReturn(Optional.of(kpi));

        when(kpi.isActive()).thenReturn(true);
        when(kpi.getCategoryId()).thenReturn(CATEGORY_ID);
    }

    @Test
    void rejectsWeightageThatDoesNotTotal100() {
        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, request("90.00")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("exactly 100");

        verifyNoInteractions(designationRepository);
    }

    @Test
    void rejectsDuplicateCategories() {
        var selection = request("50.00").categories().get(0);

        var duplicate = new DesignationMappingRequest(
                List.of(selection, selection));

        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, duplicate))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate category");
    }

    @Test
    void rejectsDuplicateKpis() {
        var kpi = new DesignationMappingRequest.KpiSelection(
                KPI_ID, "Target");

        var duplicate = new DesignationMappingRequest(List.of(
                new DesignationMappingRequest.CategorySelection(
                        CATEGORY_ID, new BigDecimal("100"),
                        List.of(kpi, kpi))
        ));

        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, duplicate))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate KPI");
    }

    @Test
    void rejectsMissingDesignation() {
        when(designationRepository.findDepartmentIdById(DESIGNATION_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, request("100")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsMissingDepartment() {
        when(designationRepository.findDepartmentIdById(DESIGNATION_ID))
                .thenReturn(Optional.of(DEPARTMENT_ID));

        when(departmentRepository.findByIdForUpdate(DEPARTMENT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, request("100")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsInactiveDesignation() {
        stubDesignation();

        when(departmentRepository.findByIdForUpdate(DEPARTMENT_ID))
                .thenReturn(Optional.of(department));

        when(designationRepository.findByIdForUpdate(DESIGNATION_ID))
                .thenReturn(Optional.of(designation));

        when(department.isActive()).thenReturn(true);
        when(designation.isActive()).thenReturn(false);

        assertThatThrownBy(() -> service.replaceMapping(
                DESIGNATION_ID, request("100")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("must be active");

        verifyNoInteractions(mappingRepository, mappingKpiRepository);
    }

    @Test
    void rejectsAStaleMappingVersionBeforeReplacingRows() {
        stubActiveCatalog();
        when(designationRepository.bumpMappingVersion(DESIGNATION_ID, 7L))
                .thenReturn(0);
        DesignationMappingRequest stale = new DesignationMappingRequest(
                request("100").categories(),
                7L
        );

        assertThatThrownBy(() -> service.replaceMapping(DESIGNATION_ID, stale))
                .isInstanceOf(com.pms.performance_management_system.common.exception_handling.ConflictException.class)
                .hasMessageContaining("changed by someone else");

        verifyNoInteractions(mappingRepository, mappingKpiRepository);
    }

    @Test
    void createsNewMapping() {
        stubActiveCatalog();

        when(mappingRepository.findAllByDesignationId(DESIGNATION_ID))
                .thenReturn(List.of());

        when(mappingRepository.save(any(DesignationCategory.class)))
                .thenAnswer(invocation -> {
                    DesignationCategory category = invocation.getArgument(0);

                    org.springframework.test.util.ReflectionTestUtils
                            .setField(category, "id", MAPPING_ID);

                    return category;
                });

        when(mappingKpiRepository.save(any(DesignationKpi.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.replaceMapping(DESIGNATION_ID, request("100"));

        assertThat(result.designationId()).isEqualTo(DESIGNATION_ID);
        assertThat(result.departmentId()).isEqualTo(DEPARTMENT_ID);
        assertThat(result.categories()).hasSize(1);

        assertThat(result.categories().get(0).weightage())
                .isEqualByComparingTo("100");

        assertThat(result.categories().get(0).kpis().get(0).kpiId())
                .isEqualTo(KPI_ID);

        verify(mappingRepository).save(any(DesignationCategory.class));
        verify(mappingKpiRepository).save(any(DesignationKpi.class));
    }

    @Test
    void reusesExistingMappingAndUpdatesTarget() {
        stubActiveCatalog();

        DesignationCategory category = mock(DesignationCategory.class);
        DesignationKpi kpi = mock(DesignationKpi.class);

        when(category.getId()).thenReturn(MAPPING_ID);
        when(category.getCategoryId()).thenReturn(CATEGORY_ID);
        when(category.getWeightage()).thenReturn(new BigDecimal("100"));

        when(kpi.getKpiId()).thenReturn(KPI_ID);
        when(kpi.getDesignationCategoryId()).thenReturn(MAPPING_ID);
        when(kpi.getTargetDescription()).thenReturn("Complete assigned work");

        when(mappingRepository.findAllByDesignationId(DESIGNATION_ID))
                .thenReturn(List.of(category));

        when(mappingKpiRepository.findAllByDesignationCategoryIdIn(
                List.of(MAPPING_ID))).thenReturn(List.of(kpi));

        var result = service.replaceMapping(DESIGNATION_ID, request("100"));

        verify(category).deactivate();
        verify(category).updateWeightage(new BigDecimal("100"));
        verify(category).activate();

        verify(kpi).deactivate();
        verify(kpi).updateTargetDescription("Complete assigned work");
        verify(kpi).activate();

        verify(mappingRepository, never()).save(any());
        verify(mappingKpiRepository, never()).save(any());

        assertThat(result.categories().get(0).kpis()).hasSize(1);
    }

    @Test
    void getMappingReturnsOnlyActiveCategoriesAndKpis() {
        when(designationRepository.findById(DESIGNATION_ID))
                .thenReturn(Optional.of(designation));

        when(designation.getDepartment()).thenReturn(department);
        when(department.getId()).thenReturn(DEPARTMENT_ID);

        DesignationCategory active = mock(DesignationCategory.class);
        DesignationCategory inactive = mock(DesignationCategory.class);

        DesignationKpi activeKpi = mock(DesignationKpi.class);
        DesignationKpi inactiveKpi = mock(DesignationKpi.class);

        when(active.isActive()).thenReturn(true);
        when(active.getId()).thenReturn(MAPPING_ID);
        when(active.getCategoryId()).thenReturn(CATEGORY_ID);
        when(active.getWeightage()).thenReturn(new BigDecimal("100"));

        when(inactive.isActive()).thenReturn(false);

        when(activeKpi.isActive()).thenReturn(true);
        when(activeKpi.getDesignationCategoryId()).thenReturn(MAPPING_ID);
        when(activeKpi.getKpiId()).thenReturn(KPI_ID);
        when(activeKpi.getTargetDescription()).thenReturn("Target");

        when(inactiveKpi.isActive()).thenReturn(false);

        when(mappingRepository.findAllByDesignationId(DESIGNATION_ID))
                .thenReturn(List.of(active, inactive));

        when(mappingKpiRepository.findAllByDesignationCategoryIdIn(
                List.of(MAPPING_ID)))
                .thenReturn(List.of(activeKpi, inactiveKpi));

        var result = service.getMapping(DESIGNATION_ID);

        assertThat(result.categories()).hasSize(1);
        assertThat(result.categories().get(0).categoryId())
                .isEqualTo(CATEGORY_ID);
        assertThat(result.categories().get(0).kpis()).hasSize(1);
        assertThat(result.categories().get(0).kpis().get(0).kpiId())
                .isEqualTo(KPI_ID);
    }

    @Test
    void getMappingReturnsEmptyCategoriesWhenNoMappingExists() {
        when(designationRepository.findById(DESIGNATION_ID))
                .thenReturn(Optional.of(designation));

        when(designation.getDepartment()).thenReturn(department);
        when(department.getId()).thenReturn(DEPARTMENT_ID);

        when(mappingRepository.findAllByDesignationId(DESIGNATION_ID))
                .thenReturn(List.of());

        var result = service.getMapping(DESIGNATION_ID);

        assertThat(result.categories()).isEmpty();
        verifyNoInteractions(mappingKpiRepository);
    }
}
