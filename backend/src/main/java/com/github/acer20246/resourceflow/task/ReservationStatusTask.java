package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 预约状态定时收敛任务（fixedDelay 避免任务堆叠）。 */
@RequiredArgsConstructor
@Component
@Slf4j
public class ReservationStatusTask {
    private final ReservationService reservationService;

    /**
     * 周期性将超过签到宽限期仍未签到的预约置为过期。
     *
     * <p>使用固定延迟调度，确保上一轮结束后再等待 10 分钟，避免任务堆叠。</p>
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10)
    public void expiredNoShow () {
        int total = reservationService.expireUnCheckedInReservations();
        log.info("处理了 {} 个过期预约", total);
    }

    /**
     * 周期性将时段已结束且已签到的预约置为已完成。
     *
     * <p>使用固定延迟调度，避免上一轮未结束时启动新一轮任务。</p>
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10)
    public void completeFinishedReservations () {
        int total = reservationService.completeFinishedReservations();
        log.info("处理了 {} 个已结束预约", total);
    }
}
