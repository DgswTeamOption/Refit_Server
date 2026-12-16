package com.option.refit.domain.notification.reminder;

import com.option.refit.domain.makeup.entity.MakeupApprovalStatus;
import com.option.refit.domain.makeup.repository.MakeupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

// 매분 실행해 1시간 안에 시작하는 승인된 보강의 학생에게 리마인더를 한 번 보낸다.
@Slf4j
@Component
@RequiredArgsConstructor
public class MakeupReminderScheduler {

    private static final long REMIND_BEFORE_MINUTES = 60;

    private final MakeupRepository makeupRepository;
    private final MakeupReminderSender sender;

    @Scheduled(cron = "0 * * * * *")
    public void sendReminders() {
        LocalDateTime now = LocalDateTime.now();
        for (Long makeupId : makeupRepository.findReminderTargetIds(
                MakeupApprovalStatus.APPROVED, now, now.plusMinutes(REMIND_BEFORE_MINUTES))) {
            try {
                sender.send(makeupId, now);
            } catch (Exception e) {
                log.warn("[보강 리마인더 발송 실패] makeupId={}", makeupId, e);
            }
        }
    }
}
