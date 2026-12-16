package com.option.refit.domain.notification.service;

import com.option.refit.domain.absence.entity.Absence;
import com.option.refit.domain.classroom.entity.ClassRoomEntity;
import com.option.refit.domain.classroom.entity.ClassRoomMemberEntity;
import com.option.refit.domain.classroom.repository.ClassRoomMemberRepository;
import com.option.refit.domain.classroom.repository.ClassRoomRepository;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.notification.entity.NotificationType;
import com.option.refit.domain.schedule.entity.ScheduleEntity;
import com.option.refit.domain.user.repository.UserRepository;
import com.option.refit.global.error.classError.exception.ClassNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

// 결석·보강·공지·일정 변경·수업 참여/탈퇴 알림 문구를 만들어 보낸다.
// 호출한 쪽의 트랜잭션에 참여하므로 본 작업이 롤백되면 알림도 함께 롤백된다.
@Component
@RequiredArgsConstructor
public class NotificationNotifier {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NotificationSendService sendService;
    private final UserRepository userRepository;
    private final ClassRoomRepository classRoomRepository;
    private final ClassRoomMemberRepository memberRepository;

    // 학생이 결석을 신청하면 담당 선생님에게
    public void absenceRequested(Absence absence) {
        ClassRoomEntity classRoom = findClass(absence.getClassId());
        sendService.send(teacherId(classRoom), absence.getStudentId(), teacherId(classRoom),
                studentName(absence.getStudentId()) + " 학생이 " + absence.getAbsenceDate() + " 결석을 신청했습니다",
                NotificationType.ABSENCE_REQUESTED);
    }

    // 학생이 결석 신청을 취소하면 담당 선생님에게
    public void absenceCancelled(Absence absence) {
        ClassRoomEntity classRoom = findClass(absence.getClassId());
        sendService.send(teacherId(classRoom), absence.getStudentId(), teacherId(classRoom),
                studentName(absence.getStudentId()) + " 학생이 " + absence.getAbsenceDate() + " 결석 신청을 취소했습니다",
                NotificationType.ABSENCE_CANCELLED);
    }

    // 선생님이 결석을 승인·반려하면 학생에게
    public void absenceProcessed(Absence absence, boolean approved) {
        ClassRoomEntity classRoom = findClass(absence.getClassId());
        sendService.send(teacherId(classRoom), absence.getStudentId(), absence.getStudentId(),
                absence.getAbsenceDate() + " 결석 신청이 " + (approved ? "승인" : "반려") + "되었습니다",
                approved ? NotificationType.ABSENCE_APPROVED : NotificationType.ABSENCE_REJECTED);
    }

    // 학생이 보강을 신청하면 담당 선생님에게
    public void makeupRequested(Makeup makeup) {
        sendService.send(makeup.getTeacherId(), makeup.getStudentId(), makeup.getTeacherId(),
                studentName(makeup.getStudentId()) + " 학생이 " + makeup.getMakeupTime().format(TIME_FORMAT) + " 보강을 신청했습니다",
                NotificationType.MAKEUP_PROPOSED);
    }

    // 선생님이 보강을 승인·거절하면 학생에게
    public void makeupProcessed(Makeup makeup, boolean approved) {
        sendService.send(makeup.getTeacherId(), makeup.getStudentId(), makeup.getStudentId(),
                makeup.getMakeupTime().format(TIME_FORMAT) + " 보강 신청이 " + (approved ? "승인" : "거절") + "되었습니다",
                approved ? NotificationType.MAKEUP_APPROVED : NotificationType.MAKEUP_REJECTED);
    }

    // 승인된 보강이 곧 시작하면 학생에게
    public void makeupReminder(Makeup makeup) {
        sendService.send(makeup.getTeacherId(), makeup.getStudentId(), makeup.getStudentId(),
                makeup.getMakeupTime().format(TIME_FORMAT) + " 보강이 곧 시작됩니다",
                NotificationType.MAKEUP_REMINDER);
    }

    // 출석하지 않은 학생이 있으면 담당 선생님에게
    public void attendanceMissing(ScheduleEntity schedule) {
        ClassRoomEntity classRoom = findClass(schedule.getClassId());
        sendService.send(teacherId(classRoom), schedule.getStudentId(), teacherId(classRoom),
                studentName(schedule.getStudentId()) + " 학생이 " + schedule.getStartTime().format(TIME_FORMAT)
                        + " " + classRoom.getName() + " 수업에 출석하지 않았습니다",
                NotificationType.ATTENDANCE_MISSING);
    }

    // 공지가 올라오면 수업에 참여 중인 학생 모두에게
    public void noticeCreated(ClassRoomEntity classRoom, String title) {
        Long teacherId = teacherId(classRoom);
        for (ClassRoomMemberEntity member : memberRepository.findAllByClassroom_IdAndLeftAtIsNull(classRoom.getId())) {
            sendService.send(teacherId, member.getUser().getId(), member.getUser().getId(),
                    classRoom.getName() + " 새 공지: " + title, NotificationType.NOTICE_CREATED);
        }
    }

    // 수업 일정이 바뀌면 해당 학생에게
    public void scheduleChanged(Long classId, Long studentId) {
        ClassRoomEntity classRoom = findClass(classId);
        sendService.send(teacherId(classRoom), studentId, studentId,
                classRoom.getName() + " 수업 일정이 변경되었습니다", NotificationType.SCHEDULE_CHANGED);
    }

    // 학생이 수업에 참여하면 담당 선생님에게
    public void classJoined(ClassRoomEntity classRoom, Long studentId) {
        sendService.send(teacherId(classRoom), studentId, teacherId(classRoom),
                studentName(studentId) + " 학생이 " + classRoom.getName() + " 수업에 참여했습니다",
                NotificationType.CLASS_JOINED);
    }

    // 학생이 수업에서 나가면 담당 선생님에게
    public void classLeft(ClassRoomEntity classRoom, Long studentId) {
        sendService.send(teacherId(classRoom), studentId, teacherId(classRoom),
                studentName(studentId) + " 학생이 " + classRoom.getName() + " 수업에서 나갔습니다",
                NotificationType.CLASS_LEFT);
    }

    private ClassRoomEntity findClass(Long classId) {
        return classRoomRepository.findById(classId)
                .orElseThrow(ClassNotFoundException::new);
    }

    private Long teacherId(ClassRoomEntity classRoom) {
        return classRoom.getTeacher().getId();
    }

    private String studentName(Long studentId) {
        return userRepository.findByIdAndDeletedAtIsNull(studentId)
                .map(user -> user.getName())
                .orElse("학생");
    }
}
