package com.option.refit.domain.notification.service;

import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.classroom.entity.ClassRoomMemberEntity;
import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.notification.entity.NotificationEntity;
import com.option.refit.domain.notification.entity.NotificationType;
import com.option.refit.domain.notification.reminder.MakeupReminderScheduler;
import com.option.refit.domain.notification.reminder.MakeupReminderSender;
import com.option.refit.domain.notification.repository.NotificationRepository;
import com.option.refit.domain.notification.service.impl.NotificationSendServiceImpl;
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
@Import({MakeupReminderScheduler.class, MakeupReminderSender.class, ClassRoomAccessValidator.class,
        NotificationNotifier.class, NotificationSendServiceImpl.class})
class MakeupReminderTest {

    @Autowired
    private MakeupReminderScheduler scheduler;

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
    void 보강_리마인더는_해당_학생이_받는다() {
        saveMakeup(LocalDateTime.now().plusMinutes(30), true);

        scheduler.sendReminders();

        assertThat(notificationRepository.findAll())
                .extracting(NotificationEntity::getRecipientId)
                .containsExactly(student.getId());
    }

    @Test
    void 보강_리마인더의_타입은_MAKEUP_REMINDER이다() {
        saveMakeup(LocalDateTime.now().plusMinutes(30), true);

        scheduler.sendReminders();

        assertThat(notificationRepository.findAll())
                .extracting(NotificationEntity::getNotificationType)
                .containsExactly(NotificationType.MAKEUP_REMINDER.name());
    }

    @Test
    void 같은_보강에는_한_번만_보낸다() {
        saveMakeup(LocalDateTime.now().plusMinutes(30), true);

        scheduler.sendReminders();
        scheduler.sendReminders();

        assertThat(notificationRepository.findAll()).hasSize(1);
    }

    @Test
    void 승인_전이거나_시간이_먼_보강_지난_보강에는_보내지_않는다() {
        saveMakeup(LocalDateTime.now().plusMinutes(30), false);
        saveMakeup(LocalDateTime.now().plusHours(2), true);
        saveMakeup(LocalDateTime.now().minusMinutes(1), true);

        scheduler.sendReminders();

        assertThat(notificationRepository.findAll()).isEmpty();
    }

    private void saveMakeup(LocalDateTime time, boolean approved) {
        Makeup makeup = Makeup.builder()
                .studentId(student.getId())
                .teacherId(teacher.getId())
                .classId(classRoom.getId())
                .makeupTime(time)
                .build();
        if (approved) {
            makeup.approve();
        }
        entityManager.persist(makeup);
    }

    private User saveUser(String email, String name, Role role) {
        User user = User.builder().emailId(email).name(name).role(role).build();
        entityManager.persist(user);
        return user;
    }
}
