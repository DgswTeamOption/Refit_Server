package com.option.refit.domain.schedule;

import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.notification.service.NotificationNotifier;
import com.option.refit.domain.schedule.dto.ScheduleRuleRequest.ScheduleRuleCreateRequest;
import com.option.refit.domain.schedule.entity.ScheduleRuleEntity;
import com.option.refit.domain.schedule.repository.ScheduleRuleRepository;
import com.option.refit.domain.schedule.rule.ScheduleRuleGenerator;
import com.option.refit.domain.schedule.service.ScheduleRuleService;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.jwt.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScheduleRuleOverlapTest {
    @Test void overlappingRulesCanBeCreated() {
        ScheduleRuleRepository repository = mock(ScheduleRuleRepository.class);
        ScheduleRuleGenerator generator = mock(ScheduleRuleGenerator.class);
        ClassRoomAccessValidator access = mock(ClassRoomAccessValidator.class);
        NotificationNotifier notifier = mock(NotificationNotifier.class);
        ScheduleRuleService service = new ScheduleRuleService(repository, generator, access, notifier);
        ScheduleRuleCreateRequest request = new ScheduleRuleCreateRequest();
        ReflectionTestUtils.setField(request, "studentId", 2L);
        ReflectionTestUtils.setField(request, "dayOfWeek", DayOfWeek.MONDAY);
        ReflectionTestUtils.setField(request, "startTime", LocalTime.of(17, 0));
        ReflectionTestUtils.setField(request, "endTime", LocalTime.of(18, 0));
        when(access.isActiveMember(1L, 2L)).thenReturn(true);
        lenient().when(repository.findByClassIdAndDayOfWeek(1L, DayOfWeek.MONDAY)).thenReturn(List.of(
                ScheduleRuleEntity.builder().classId(1L).studentId(2L).dayOfWeek(DayOfWeek.MONDAY)
                        .startTime(LocalTime.of(17, 0)).endTime(LocalTime.of(18, 0)).build()));
        when(repository.save(any(ScheduleRuleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.create(new JwtPrincipal(3L, Role.TEACHER), 1L, request);
        verify(repository).save(any(ScheduleRuleEntity.class));
        verify(generator).generate(any(ScheduleRuleEntity.class));
    }
}
