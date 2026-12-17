package com.option.refit.domain.notification.service;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.attendance.entity.Attendance;
import com.option.refit.domain.attendance.entity.AttendanceMethod;
import com.option.refit.domain.attendance.entity.AttendanceStatus;
import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.classroom.entity.ClassRoomMemberEntity;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.notification.entity.NotificationEntity;
import com.option.refit.domain.notification.entity.NotificationType;
import com.option.refit.domain.notification.reminder.AbsenceAlertScheduler;
import com.option.refit.domain.notification.reminder.AbsenceAlertSender;
import com.option.refit.domain.notification.repository.NotificationRepository;
import com.option.refit.domain.notification.service.impl.NotificationSendServiceImpl;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.domain.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({AbsenceAlertScheduler.class, AbsenceAlertSender.class, ClassRoomAccessValidator.class,
        NotificationNotifier.class, NotificationSendServiceImpl.class})
class AbsenceAlertTest {

    @Autowired
    private AbsenceAlertScheduler scheduler;

    @Autowired
    private NotificationRepository notificationRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User teacher;
    private User student;
    private ClassRoomEntity classRoom;

    @BeforeEach
    void setUp() {
        teacher = saveUser("teacher@test.com", "김선생", Role.TEACHER);
        student = saveUser("student@test.com", "이학생", Role.STUDENT);
        classRoom = ClassRoomEntity.create("수학", teacher, "ABCD1234");
        entityManager.persist(classRoom);
        entityManager.persist(ClassRoomMemberEntity.create(classRoom, student));
    }

    @Test
    void 무단결석_알림은_담당_선생님이_받는다() {
        saveSchedule(LocalDateTime.now().minusMinutes(70));

        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll())
                .extracting(NotificationEntity::getRecipientId)
                .containsExactly(teacher.getId());
    }

    @Test
    void 무단결석_알림의_타입은_ATTENDANCE_MISSING이다() {
        saveSchedule(LocalDateTime.now().minusMinutes(70));

        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll())
                .extracting(NotificationEntity::getNotificationType)
                .containsExactly(NotificationType.ATTENDANCE_MISSING.name());
    }

    @Test
    void 같은_회차에는_한_번만_보낸다() {
        saveSchedule(LocalDateTime.now().minusMinutes(70));

        scheduler.sendAlerts();
        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll()).hasSize(1);
    }

    @Test
    void 출석_가능_시간이_남았거나_오래_지난_회차에는_보내지_않는다() {
        saveSchedule(LocalDateTime.now().minusMinutes(40));
        saveSchedule(LocalDateTime.now().minusHours(3));

        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll()).isEmpty();
    }

    @Test
    void 출석_기록이_있으면_보내지_않는다() {
        ScheduleEntity schedule = saveSchedule(LocalDateTime.now().minusMinutes(70));
        entityManager.persist(Attendance.builder()
                .classId(classRoom.getId())
                .scheduleId(schedule.getId())
                .studentId(student.getId())
                .attendanceDate(schedule.getStartTime().toLocalDate())
                .status(AttendanceStatus.PRESENT)
                .method(AttendanceMethod.NFC)
                .build());

        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll()).isEmpty();
    }

    @Test
    void 승인된_결석이_있으면_보내지_않는다() {
        ScheduleEntity schedule = saveSchedule(LocalDateTime.now().minusMinutes(70));
        Absence absence = Absence.builder()
                .studentId(student.getId())
                .classId(classRoom.getId())
                .absenceDate(schedule.getStartTime().toLocalDate())
                .reason("병원")
                .build();
        absence.approve();
        entityManager.persist(absence);

        scheduler.sendAlerts();

        assertThat(notificationRepository.findAll()).isEmpty();
    }

    private ScheduleEntity saveSchedule(LocalDateTime start) {
        ScheduleEntity schedule = ScheduleEntity.builder()
                .classId(classRoom.getId())
                .studentId(student.getId())
                .startTime(start)
                .endTime(start.plusHours(1))
                .build();
        entityManager.persist(schedule);
        return schedule;
    }

    private User saveUser(String email, String name, Role role) {
        User user = User.builder().emailId(email).name(name).role(role).build();
        entityManager.persist(user);
        return user;
    }
}
