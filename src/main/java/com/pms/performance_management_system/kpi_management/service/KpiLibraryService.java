package com.pms.performance_management_system.kpi_management.service;


import org.springframework.transaction.annotation.Isolation;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.common.utiity.Versions;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.department_management.entity.Department;
import com.pms.performance_management_system.department_management.repository.DepartmentRepository;
import com.pms.performance_management_system.kpi_management.dto.DepartmentOption;
import com.pms.performance_management_system.kpi_management.dto.ItemRequest;
import com.pms.performance_management_system.kpi_management.dto.ItemResponse;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.kpi_management.entity.CatalogItem;
import com.pms.performance_management_system.kpi_management.entity.Kpi;
import com.pms.performance_management_system.kpi_management.entity.KpiCategory;
import com.pms.performance_management_system.kpi_management.repository.KpiCategoryRepository;
import com.pms.performance_management_system.kpi_management.repository.KpiRepository;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class KpiLibraryService {

    private final DepartmentRepository departments;
    private final KpiCategoryRepository categories;
    private final KpiRepository kpis;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    @Transactional(readOnly = true)
    public List<DepartmentOption> departments() {
        return categories.findActiveDepartments();
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> categories(
            Long departmentId, String q, int page, int size) {
        return categories(departmentId, q, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> categories(
            Long departmentId, String q, Boolean active, int page, int size) {

        return PageResponse.of(
                categories.search(
                        departmentId, likePattern(q), active, Paging.of(page, size, Sort.by("name"))
                ).map(this::toResponse)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> kpis(
            Long categoryId, String q, int page, int size) {
        return kpis(categoryId, q, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> kpis(
            Long categoryId, String q, Boolean active, int page, int size) {

        category(categoryId);

        return PageResponse.of(
                kpis.search(
                        categoryId, likePattern(q), active, Paging.of(page, size, Sort.by("name"))
                ).map(this::toResponse)
        );
    }

    private static String likePattern(String query) {
        String value = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse createCategory(Long departmentId, ItemRequest request) {

        Department department = lockDepartment(departmentId);
        requireActiveDepartment(department);

        unique(categories.existsByDepartmentIdAndNameIgnoreCase(
                departmentId, request.name().trim()
        ));

        KpiCategory category = new KpiCategory(
                departmentId,
                request.name(),
                request.description()
        );

        KpiCategory saved = categories.save(category);
        audit.record("KPI_CATEGORY", saved.getId(), "CREATE", currentUser.userId(), null);
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse createKpi(Long categoryId, ItemRequest request) {

        requireMeasure(request);

        // Lock the parent hierarchy in a consistent order.
        Department department = lockDepartment(departmentIdOf(categoryId));
        requireActiveDepartment(department);

        KpiCategory category = lockCategory(categoryId);
        requireActiveCategory(category);

        unique(kpis.existsByCategoryIdAndNameIgnoreCase(
                categoryId, request.name().trim()
        ));

        Kpi kpi = new Kpi(
                categoryId,
                request.name(),
                request.description()
        );

        Kpi saved = kpis.save(kpi);
        audit.record("KPI", saved.getId(), "CREATE", currentUser.userId(), null);
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse updateCategory(Long id, ItemRequest request) {

        Long departmentId = departmentIdOf(id);
        lockDepartment(departmentId);
        KpiCategory category = lockCategory(id);

        unique(categories.existsByDepartmentIdAndNameIgnoreCaseAndIdNot(
                category.getDepartmentId(),
                request.name().trim(),
                id
        ));

        update(category, request);
        categories.flush();

        audit.record("KPI_CATEGORY", id, "UPDATE", currentUser.userId(), null);
        return toResponse(category);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ItemResponse updateKpi(Long id, ItemRequest request) {

        requireMeasure(request);

        Long categoryId = kpis.findCategoryIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("KPI not found"));
        lockDepartment(departmentIdOf(categoryId));
        lockCategory(categoryId);
        Kpi kpi = lockKpi(id);

        unique(kpis.existsByCategoryIdAndNameIgnoreCaseAndIdNot(
                kpi.getCategoryId(),
                request.name().trim(),
                id
        ));

        update(kpi, request);
        kpis.flush();

        audit.record("KPI", id, "UPDATE", currentUser.userId(), null);
        return toResponse(kpi);
    }

    public void setCategoryActive(Long id, boolean active) {

        Department department = lockDepartment(departmentIdOf(id));

        KpiCategory category = lockCategory(id);

        if (active) {
            requireActiveDepartment(department);
        }

        category.setActive(active);
        audit.record("KPI_CATEGORY", id, active ? "REACTIVATE" : "DEACTIVATE",
                currentUser.userId(), null);
    }

    public void setKpiActive(Long id, boolean active) {

        Long categoryId = kpis.findCategoryIdById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("KPI not found"));

        Department department = lockDepartment(departmentIdOf(categoryId));

        KpiCategory category = lockCategory(categoryId);

        Kpi kpi = lockKpi(id);

        if (active) {
            requireActiveDepartment(department);
            requireActiveCategory(category);
        }

        kpi.setActive(active);
        audit.record("KPI", id, active ? "REACTIVATE" : "DEACTIVATE",
                currentUser.userId(), null);
    }

    private Long departmentIdOf(Long categoryId) {

        return categories.findDepartmentIdById(categoryId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));
    }

    private void update(CatalogItem item, ItemRequest request) {

        Versions.check(item.getVersion(), request.version());

        item.rename(request.name(), request.description());
    }

    private void requireMeasure(ItemRequest request) {

        if (request.description() == null
                || request.description().isBlank()) {

            throw new BusinessRuleException(
                    "Describe how the KPI is measured"
            );
        }
    }

    private void requireActiveDepartment(Department department) {

        if (!department.isActive()) {
            throw new BusinessRuleException(
                    "Reactivate the department before performing this operation"
            );
        }
    }

    private void requireActiveCategory(KpiCategory category) {

        if (!category.isActive()) {
            throw new BusinessRuleException(
                    "Reactivate the category before performing this operation"
            );
        }
    }

    private void unique(boolean taken) {

        if (taken) {
            throw new ConflictException("That name is already used");
        }
    }

    private Department lockDepartment(Long id) {

        return departments.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Department not found"));
    }

    private KpiCategory lockCategory(Long id) {

        return categories.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));
    }

    private Kpi lockKpi(Long id) {

        return kpis.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("KPI not found"));
    }

    private KpiCategory category(Long id) {

        return categories.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));
    }

    private ItemResponse toResponse(KpiCategory category) {

        return response(
                category,
                category.getId(),
                category.getDepartmentId()
        );
    }

    private ItemResponse toResponse(Kpi kpi) {

        return response(
                kpi,
                kpi.getId(),
                kpi.getCategoryId()
        );
    }

    private ItemResponse response(
            CatalogItem item,
            Long id,
            Long parentId) {

        return new ItemResponse(
                id,
                parentId,
                item.getName(),
                item.getDescription(),
                item.isActive(),
                item.getVersion()
        );
    }
}