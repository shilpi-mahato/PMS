package com.pms.performance_management_system.designation_management.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.designation_management.dto.DesignationOption;
import com.pms.performance_management_system.designation_management.entity.Designation;
import com.pms.performance_management_system.designation_management.repository.DesignationRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class DesignationServiceTest {

    @Test
    void shouldReturnActiveDesignationsForRequestedDepartment() {
        DesignationRepository repository = mock(DesignationRepository.class);
        Designation designation = mock(Designation.class);
        when(designation.getId()).thenReturn(11L);
        when(designation.getName()).thenReturn("Senior Analyst");
        when(repository.findByDepartment_IdAndActiveTrueOrderByName(4L)).thenReturn(List.of(designation));

        List<DesignationOption> result = new DesignationService(repository).listActive(4L);

        assertThat(result).containsExactly(new DesignationOption(11L, "Senior Analyst"));
        verify(repository).findByDepartment_IdAndActiveTrueOrderByName(4L);
    }
}
