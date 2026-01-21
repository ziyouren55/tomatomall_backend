package com.example.tomatomall.service;

import com.example.tomatomall.vo.products.RecommendSearchResultVO;

public interface HotProductService {

    /**
     * 获取热门推荐商品列表
     * @param page 页码（从0开始）
     * @param pageSize 每页数量
     * @return 热门推荐商品结果
     */
    RecommendSearchResultVO getHotRecommendations(Integer page, Integer pageSize);

    /**
     * 增加商品点击量
     * @param productId 商品ID
     */
    void incrementClickCount(Integer productId);

    /**
     * 增加商品销量
     * @param productId 商品ID
     * @param quantity 销量增量
     */
    void incrementSalesCount(Integer productId, Integer quantity);

    /**
     * 更新商品评分
     * @param productId 商品ID
     * @param newRate 新评分
     */
    void updateProductRate(Integer productId, Float newRate);

    /**
     * 刷新热门商品排行榜（定时任务调用）
     */
    void refreshHotProductsRanking();

    /**
     * 初始化商品统计数据（新商品上架时调用）
     * @param productId 商品ID
     */
    void initializeProductStats(Integer productId);
}
