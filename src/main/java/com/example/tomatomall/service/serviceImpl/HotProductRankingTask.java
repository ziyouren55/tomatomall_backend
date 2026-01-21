package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.service.HotProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 热门商品排行榜定时刷新任务
 */
@Component
public class HotProductRankingTask {

    @Autowired
    private HotProductService hotProductService;

    /**
     * 每10秒刷新一次热门商品排行榜（测试用）
     */
    @Scheduled(fixedRate = 10000) // 10秒 = 10000毫秒
    public void refreshHotProductsRanking() {
        try {
            hotProductService.refreshHotProductsRanking();
        } catch (Exception e) {
            // 记录错误日志，这里简化处理
            System.err.println("刷新热门商品排行榜失败: " + e.getMessage());
        }
    }
}
