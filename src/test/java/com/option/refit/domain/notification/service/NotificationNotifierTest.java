package com.option.refit.domain.notification.service;

import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.notification.entity.NotificationEntity;
import com.option.refit.domain.notification.entity.NotificationType;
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

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({NotificationNotifier.class, NotificationSendServiceImpl.class})
class NotificationNotifierTest {

    @Autowired
    private NotificationNotifier notifier;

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
    }

    @Test
    void 수업_참여_알림은_담당_선생님이_받는다() {
        notifier.classJoined(classRoom, student.getId());

        assertThat(savedNotification().getRecipientId()).isEqualTo(teacher.getId());
    }

    @Test
    void 수업_참여_알림의_타입은_CLASS_JOINED이다() {
        notifier.classJoined(classRoom, student.getId());

        NotificationEntity notification = savedNotification();
        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.CLASS_JOINED.name());
        assertThat(notification.getMessage()).isEqualTo("이학생 학생이 수학 수업에 참여했습니다");
    }

    @Test
    void 수업_탈퇴_알림은_담당_선생님이_받는다() {
        notifier.classLeft(classRoom, student.getId());

        assertThat(savedNotification().getRecipientId()).isEqualTo(teacher.getId());
    }

    @Test
    void 수업_탈퇴_알림의_타입은_CLASS_LEFT이다() {
        notifier.classLeft(classRoom, student.getId());

        NotificationEntity notification = savedNotification();
        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.CLASS_LEFT.name());
        assertThat(notification.getMessage()).isEqualTo("이학생 학생이 수학 수업에서 나갔습니다");
    }

    private User saveUser(String email, String name, Role role) {
        User user = User.builder().emailId(email).name(name).role(role).build();
        entityManager.persist(user);
        return user;
    }

    private NotificationEntity savedNotification() {
        entityManager.flush();
        entityManager.clear();
        assertThat(notificationRepository.findAll()).hasSize(1);
        return notificationRepository.findAll().get(0);
    }
}
