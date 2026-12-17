package com.option.refit.domain.notification.reminder;

import com.option.refit.domain.schedule.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

// 매분 실행해 출석 가능 시간이 지난 회차의 무단결석을 알린다.
@Slf4j
@Component
@RequiredArgsConstructor
public class AbsenceAlertScheduler {

    // 지난 회차가 한꺼번에 알림으로 가지 않도록 최근 것만 확인한다
    private static final long LOOKBACK_MINUTES = 60;

    private final ScheduleRepository scheduleRepository;
    private final AbsenceAlertSender sender;

    @Value("${attendance.nfc.after-start-minutes:60}")
    private long afterStartMinutes;

    @Scheduled(cron = "0 * * * * *")
    public void sendAlerts() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime to = now.minusMinutes(afterStartMinutes);
        for (Long scheduleId : scheduleRepository.findAbsenceCheckTargetIds(to.minusMinutes(LOOKBACK_MINUTES), to)) {
            try {
                sender.send(scheduleId, now);
            } catch (Exception e) {
                log.warn("[무단결석 알림 실패] scheduleId={}", scheduleId, e);
            }
        }
    }
}
