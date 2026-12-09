package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 预约与时段状态定时任务。
 *
 * <p>任务均使用 {@code fixedDelay}（上一次执行完才开始计时），避免任务堆叠；
 * 每次执行循环到没有可处理数据为止，防止积压追不上。</p>
 */
@RequiredArgsConstructor
@Component
@Slf4j
public class ReservationStatusTask {
    private final ReservationService reservationService;

    /**
     * 处理过期预约，将超过开始时间仍未签到的预约置为已过期。
     *
     * <p>循环分批处理直到没有可处理数据；上一次执行结束后间隔 10 分钟再次触发。</p>
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10) //10分钟执行一次
    public void expiredNoShow () {
        int total = 0;
        int handled = 0;
        while((handled = reservationService.expireUnCheckedInReservations()) > 0) {
            total += handled;
        }
        log.info("处理了 {} 个过期预约", total);
    }

    /**
     * 处理已结束预约，将使用时间已过且已签到的预约置为已完成。
     *
     * <p>循环分批处理直到没有可处理数据；上一次执行结束后间隔 10 分钟再次触发。</p>
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10 ) //10分钟执行一次
    public void completeFinishedReservations () {
        int total = 0;
        int handled = 0;
        while((handled = reservationService.completeFinishedReservations()) > 0) {
            total += handled;
        }
        log.info("处理了 {} 个已结束预约", total);
    }
}
