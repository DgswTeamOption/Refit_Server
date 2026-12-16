package com.option.refit.domain.notification.reminder;

import com.option.refit.domain.classroom.service.ClassRoomAccessValidator;
import com.option.refit.domain.makeup.entity.Makeup;
import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import com.option.refit.domain.notification.service.NotificationNotifier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// 보강 한 건의 발송 기록과 알림 저장을 한 트랜잭션으로 묶는다.
// 알림 저장이 실패하면 발송 기록도 롤백되어 다음 실행에서 다시 시도한다.
@Component
@RequiredArgsConstructor
public class MakeupReminderSender {

    private final MakeupRepository makeupRepository;
    private final ClassRoomAccessValidator accessValidator;
    private final NotificationNotifier notifier;

    @Transactional
    public void send(Long makeupId, LocalDateTime now) {
        if (makeupRepository.claimReminder(makeupId, MakeupApprovalStatus.APPROVED, now) == 0) {
            return;
        }
        Makeup makeup = makeupRepository.findById(makeupId).orElseThrow();
        // 수업을 나간 학생에게는 보내지 않는다
        if (accessValidator.isActiveMember(makeup.getClassId(), makeup.getStudentId())) {
            notifier.makeupReminder(makeup);
        }
    }
}
