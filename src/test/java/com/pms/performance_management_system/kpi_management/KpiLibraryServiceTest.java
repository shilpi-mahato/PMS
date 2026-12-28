
package com.pms.performance_management_system.kpi_management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.kpi_management.dto.ItemRequest;
import com.pms.performance_management_system.kpi_management.entity.Kpi;
import com.pms.performance_management_system.kpi_management.entity.KpiCategory;
import com.pms.performance_management_system.kpi_management.repository.KpiCategoryRepository;
import com.pms.performance_management_system.kpi_management.repository.KpiRepository;
import com.pms.performance_management_system.kpi_management.service.KpiLibraryService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class KpiLibraryServiceTest {

    @Mock
    private DepartmentRepository departments;

    @Mock
    private KpiCategoryRepository categories;

    @Mock
    private KpiRepository kpis;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private AuditLog audit;

    @InjectMocks
    private KpiLibraryService service;

    private Department department;
    private KpiCategory category;

    @BeforeEach
    void setUp() {
        department = mock(Department.class);

        category = new KpiCategory(5L, "Delivery", null);
        ReflectionTestUtils.setField(category, "id", 1L);
    }

    @Test
    void unknownDepartmentIsRejected() {

        when(departments.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.createCategory(99L, request("Delivery", null, null)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(categories, never()).save(any());
    }

    @Test
    void duplicateCategoryNameIsRejected() {

        when(department.isActive()).thenReturn(true);

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.existsByDepartmentIdAndNameIgnoreCase(
                5L, "Delivery"))
                .thenReturn(true);

        assertThatThrownBy(() ->
                service.createCategory(5L, request("Delivery", null, null)))
                .isInstanceOf(ConflictException.class);

        verify(categories, never()).save(any());
    }

    @Test
    void createCategoryUnderActiveDepartmentSucceeds() {

        when(department.isActive()).thenReturn(true);

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.existsByDepartmentIdAndNameIgnoreCase(
                5L, "Delivery"))
                .thenReturn(false);

        when(categories.save(any(KpiCategory.class)))
                .thenAnswer(invocation -> {
                    KpiCategory saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 1L);
                    return saved;
                });

        var response = service.createCategory(
                5L, request("Delivery", null, null));

        assertThat(response.name()).isEqualTo("Delivery");
        verify(categories).save(any(KpiCategory.class));
    }

    @Test
    void inactiveDepartmentRejectsCategoryCreation() {

        when(department.isActive()).thenReturn(false);

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        assertThatThrownBy(() ->
                service.createCategory(5L, request("Delivery", null, null)))
                .isInstanceOf(BusinessRuleException.class);

        verify(categories, never()).save(any());
    }

    @Test
    void kpiNeedsMeasurementDescription() {

        assertThatThrownBy(() ->
                service.createKpi(1L, request("On time", " ", null)))
                .isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(departments, categories, kpis);
    }

    @Test
    void inactiveCategoryRejectsNewKpi() {

        when(department.isActive()).thenReturn(true);
        category.setActive(false);

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        assertThatThrownBy(() ->
                service.createKpi(
                        1L, request("On time", "By due date", null)))
                .isInstanceOf(BusinessRuleException.class);

        verify(kpis, never()).save(any());
    }

    @Test
    void inactiveDepartmentRejectsNewKpi() {

        when(department.isActive()).thenReturn(false);

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        assertThatThrownBy(() ->
                service.createKpi(
                        1L, request("On time", "By due date", null)))
                .isInstanceOf(BusinessRuleException.class);

        verify(kpis, never()).save(any());
        verify(categories, never()).findByIdForUpdate(any());
    }

    @Test
    void createKpiUnderActiveHierarchySucceeds() {

        when(department.isActive()).thenReturn(true);

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        when(kpis.existsByCategoryIdAndNameIgnoreCase(1L, "On time"))
                .thenReturn(false);

        when(kpis.save(any(Kpi.class)))
                .thenAnswer(invocation -> {
                    Kpi saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 1L);
                    return saved;
                });

        var response = service.createKpi(
                1L, request("On time", "By due date", null));

        assertThat(response.name()).isEqualTo("On time");
        verify(kpis).save(any(Kpi.class));
    }

    @Test
    void reactivatingCategoryUnderInactiveDepartmentIsRejected() {

        when(department.isActive()).thenReturn(false);
        category.setActive(false);

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        assertThatThrownBy(() ->
                service.setCategoryActive(1L, true))
                .isInstanceOf(BusinessRuleException.class);

        assertThat(category.isActive()).isFalse();
    }

    @Test
    void reactivatingKpiUnderInactiveCategoryIsRejected() {

        when(department.isActive()).thenReturn(true);
        category.setActive(false);

        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "id", 10L);
        ReflectionTestUtils.setField(kpi, "active", false);

        when(kpis.findCategoryIdById(10L))
                .thenReturn(Optional.of(1L));

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        when(kpis.findByIdForUpdate(10L))
                .thenReturn(Optional.of(kpi));

        assertThatThrownBy(() ->
                service.setKpiActive(10L, true))
                .isInstanceOf(BusinessRuleException.class);

        assertThat(kpi.isActive()).isFalse();
    }

    @Test
    void staleVersionIsRejected() {

        ReflectionTestUtils.setField(category, "version", 2L);

        stubCategoryUpdate();

        assertThatThrownBy(() ->
                service.updateCategory(
                        1L, request("New name", null, 1L)))
                .isInstanceOf(ConflictException.class);

        assertThat(category.getName()).isEqualTo("Delivery");
    }

    @Test
    void deactivateCategoryIsSoftDelete() {

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        service.setCategoryActive(1L, false);

        assertThat(category.isActive()).isFalse();

        verify(categories, never()).delete(any());
    }

    @Test
    void departmentsReturnsActiveDepartmentOptions() {
        when(categories.findActiveDepartments()).thenReturn(List.of());

        assertThat(service.departments()).isEmpty();

        verify(categories).findActiveDepartments();
        verifyNoInteractions(departments, kpis);
    }

    @Test
    void categoriesReturnsMappedResultsWithNormalizedPagination() {
        var page = new PageImpl<>(List.of(category));

        when(categories.search(
                eq(5L), eq("%del%"), eq(null), any(Pageable.class)))
                .thenReturn(page);

        var result = service.categories(5L, "Del", -1, 500);

        assertThat(result).isNotNull();

        var captor = ArgumentCaptor.forClass(Pageable.class);

        verify(categories)
                .search(eq(5L), eq("%del%"), eq(null), captor.capture());

        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(100);
        assertThat(pageable.getSort())
                .isEqualTo(Sort.by("name"));
    }

    @Test
    void kpisReturnsResultsForExistingCategory() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "id", 10L);

        when(categories.findById(1L))
                .thenReturn(Optional.of(category));

        when(kpis.search(
                eq(1L), eq("%on%"), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(kpi)));

        assertThat(service.kpis(1L, "On", 0, 10))
                .isNotNull();

        verify(kpis)
                .search(eq(1L), eq("%on%"), eq(null), any(Pageable.class));
    }

    @Test
    void listingKpisForUnknownCategoryIsRejected() {
        when(categories.findById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.kpis(99L, "", 0, 10))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Category not found");

        verifyNoInteractions(kpis);
    }

    @Test
    void updateCategoryWithCurrentVersionSucceeds() {
        ReflectionTestUtils.setField(category, "version", 2L);

        stubCategoryUpdate();

        var result = service.updateCategory(
                1L, request("Quality", "Quality metrics", 2L));

        assertThat(result.name()).isEqualTo("Quality");
        assertThat(result.description()).isEqualTo("Quality metrics");

        verify(categories)
                .existsByDepartmentIdAndNameIgnoreCaseAndIdNot(
                        5L, "Quality", 1L);

        verify(categories).flush();
        verify(categories, never()).findById(1L);
        var lockOrder = inOrder(departments, categories);
        lockOrder.verify(departments).findByIdForUpdate(5L);
        lockOrder.verify(categories).findByIdForUpdate(1L);
    }

    @Test
    void updateCategoryRejectsDuplicateName() {
        stubCategoryUpdate();

        when(categories.existsByDepartmentIdAndNameIgnoreCaseAndIdNot(
                5L, "Quality", 1L))
                .thenReturn(true);

        assertThatThrownBy(() ->
                service.updateCategory(
                        1L, request("Quality", null, null)))
                .isInstanceOf(ConflictException.class);

        assertThat(category.getName()).isEqualTo("Delivery");

        verify(categories, never()).flush();
    }

    @Test
    void updateKpiWithCurrentVersionSucceeds() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "id", 10L);
        ReflectionTestUtils.setField(kpi, "version", 2L);

        stubKpiUpdate(kpi);

        var result = service.updateKpi(
                10L, request("On-time delivery", "Monthly", 2L));

        assertThat(result.name()).isEqualTo("On-time delivery");
        assertThat(result.description()).isEqualTo("Monthly");

        verify(kpis)
                .existsByCategoryIdAndNameIgnoreCaseAndIdNot(
                        1L, "On-time delivery", 10L);

        verify(kpis).flush();
        verify(kpis, never()).findById(10L);
        var lockOrder = inOrder(departments, categories, kpis);
        lockOrder.verify(departments).findByIdForUpdate(5L);
        lockOrder.verify(categories).findByIdForUpdate(1L);
        lockOrder.verify(kpis).findByIdForUpdate(10L);
    }

    @Test
    void updateKpiRejectsDuplicateName() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        stubKpiUpdate(kpi);

        when(kpis.existsByCategoryIdAndNameIgnoreCaseAndIdNot(
                1L, "Quality", 10L))
                .thenReturn(true);

        assertThatThrownBy(() ->
                service.updateKpi(
                        10L, request("Quality", "Monthly", null)))
                .isInstanceOf(ConflictException.class);

        assertThat(kpi.getName()).isEqualTo("On time");

        verify(kpis, never()).flush();
    }

    @Test
    void updateKpiRejectsStaleVersion() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "version", 2L);

        stubKpiUpdate(kpi);

        assertThatThrownBy(() ->
                service.updateKpi(
                        10L, request("Quality", "Monthly", 1L)))
                .isInstanceOf(ConflictException.class);

        assertThat(kpi.getName()).isEqualTo("On time");

        verify(kpis, never()).flush();
    }

    @Test
    void updateKpiRequiresMeasurementDescription() {
        assertThatThrownBy(() ->
                service.updateKpi(
                        10L, request("Quality", null, 1L)))
                .isInstanceOf(BusinessRuleException.class);

        verifyNoInteractions(kpis);
    }

    @Test
    void deactivateKpiPreservesRecord() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "id", 10L);

        when(kpis.findCategoryIdById(10L))
                .thenReturn(Optional.of(1L));

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        when(kpis.findByIdForUpdate(10L))
                .thenReturn(Optional.of(kpi));

        service.setKpiActive(10L, false);

        assertThat(kpi.isActive()).isFalse();

        verify(kpis, never()).delete(any());
    }

    @Test
    void reactivateKpiUnderActiveHierarchySucceeds() {
        Kpi kpi = new Kpi(1L, "On time", "By due date");

        ReflectionTestUtils.setField(kpi, "id", 10L);
        kpi.setActive(false);

        when(department.isActive()).thenReturn(true);

        when(kpis.findCategoryIdById(10L))
                .thenReturn(Optional.of(1L));

        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));

        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));

        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));

        when(kpis.findByIdForUpdate(10L))
                .thenReturn(Optional.of(kpi));

        service.setKpiActive(10L, true);

        assertThat(kpi.isActive()).isTrue();
    }

    @Test
    void unknownKpiIsRejected() {

        when(kpis.findCategoryIdById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.setKpiActive(99L, false))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("KPI not found");
    }

    private ItemRequest request(
            String name,
            String description,
            Long version) {

        return new ItemRequest(name, description, version);
    }

    private void stubCategoryUpdate() {
        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));
        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));
        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));
    }

    private void stubKpiUpdate(Kpi kpi) {
        when(kpis.findCategoryIdById(10L))
                .thenReturn(Optional.of(1L));
        when(categories.findDepartmentIdById(1L))
                .thenReturn(Optional.of(5L));
        when(departments.findByIdForUpdate(5L))
                .thenReturn(Optional.of(department));
        when(categories.findByIdForUpdate(1L))
                .thenReturn(Optional.of(category));
        when(kpis.findByIdForUpdate(10L))
                .thenReturn(Optional.of(kpi));
    }
}
