package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.po.Product;
import com.example.tomatomall.repository.ProductRepository;
import com.example.tomatomall.service.HotProductService;
import com.example.tomatomall.vo.products.ProductVO;
import com.example.tomatomall.vo.products.RecommendProductVO;
import com.example.tomatomall.vo.products.RecommendSearchResultVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class HotProductServiceImpl implements HotProductService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private ProductRepository productRepository;

    // Redis Key定义
    private static final String HOT_PRODUCTS_KEY = "hot:products"; // ZSET: 商品热度排行榜
    private static final String HOT_PRODUCT_STATS_PREFIX = "hot:product:stats:"; // Hash前缀: 商品统计数据

    // 权重常量
    private static final double SALES_WEIGHT = 0.4; // 销量权重
    private static final double CLICKS_WEIGHT = 0.3; // 点击量权重
    private static final double RATE_WEIGHT = 0.3; // 评分权重

    // 缓存时间（秒）
    private static final long HOT_PRODUCTS_CACHE_TIME = 10; // 热门商品列表缓存10秒（测试用）

    @Override
    public RecommendSearchResultVO getHotRecommendations(Integer page, Integer pageSize) {
        // 参数验证
        if (page == null || page < 0) page = 0;
        if (pageSize == null || pageSize <= 0) pageSize = 12;
        if (pageSize > 100) pageSize = 100;

        // 尝试从Redis缓存获取
        Set<Object> productIds = redisTemplate.opsForZSet().reverseRange(
            HOT_PRODUCTS_KEY,
            page * pageSize,
            (page + 1) * pageSize - 1
        );

        if (productIds == null || productIds.isEmpty()) {
            // 如果缓存为空，重新计算热门商品
            refreshHotProductsRanking();

            // 重新获取
            productIds = redisTemplate.opsForZSet().reverseRange(
                HOT_PRODUCTS_KEY,
                page * pageSize,
                (page + 1) * pageSize - 1
            );
        }

        List<RecommendProductVO> resultProducts = new ArrayList<>();
        if (productIds != null && !productIds.isEmpty()) {
            // 批量获取商品信息
            List<Integer> ids = productIds.stream()
                .map(id -> Integer.valueOf(id.toString()))
                .collect(Collectors.toList());

            List<Product> products = productRepository.findAllById((Iterable<Integer>) ids);

            // 保持Redis中的顺序
            Map<Integer, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

            for (Integer id : ids) {
                Product product = productMap.get(id);
                if (product != null) {
                    RecommendProductVO recommendProduct = new RecommendProductVO();
                    recommendProduct.setProduct(product.toVO());
                    recommendProduct.setPriority(null); // 热门推荐不需要优先级
                    resultProducts.add(recommendProduct);
                }
            }
        }

        // 获取总数
        Long total = redisTemplate.opsForZSet().size(HOT_PRODUCTS_KEY);
        if (total == null) total = 0L;

        return new RecommendSearchResultVO(resultProducts, total, page, pageSize);
    }

    @Override
    public void incrementClickCount(Integer productId) {
        if (productId == null) return;

        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        // 增加点击量
        redisTemplate.opsForHash().increment(statsKey, "clicks", 1);

        // 更新热度分数
        updateHotScore(productId);
    }

    @Override
    public void incrementSalesCount(Integer productId, Integer quantity) {
        if (productId == null || quantity == null || quantity <= 0) return;

        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        // 增加销量
        redisTemplate.opsForHash().increment(statsKey, "sales", quantity);

        // 更新热度分数
        updateHotScore(productId);
    }

    @Override
    public void updateProductRate(Integer productId, Float newRate) {
        if (productId == null || newRate == null) return;

        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        // 更新评分
        redisTemplate.opsForHash().put(statsKey, "rate", newRate);

        // 更新热度分数
        updateHotScore(productId);
    }

    @Override
    public void refreshHotProductsRanking() {
        // 获取所有商品（这里简化处理，实际应该分页处理大量数据）
        List<Product> allProducts = productRepository.findAll();

        // 清除旧的排行榜
        redisTemplate.delete(HOT_PRODUCTS_KEY);

        // 重新计算所有商品的热度分数
        for (Product product : allProducts) {
            initializeProductStatsIfNeeded(product.getId());
            updateHotScore(product.getId());
        }

        // 设置缓存过期时间
        redisTemplate.expire(HOT_PRODUCTS_KEY, HOT_PRODUCTS_CACHE_TIME, java.util.concurrent.TimeUnit.SECONDS);
    }

    @Override
    public void initializeProductStats(Integer productId) {
        if (productId == null) return;

        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        // 检查是否已初始化
        if (!redisTemplate.opsForHash().hasKey(statsKey, "initialized")) {
            // 从数据库获取商品的实际数据
            Optional<Product> productOpt = productRepository.findById(productId);

            Map<String, Object> initialStats = new HashMap<>();
            if (productOpt.isPresent()) {
                Product product = productOpt.get();
                // 使用数据库中的实际销量数据
                initialStats.put("sales", product.getSalesCount() != null ? product.getSalesCount() : 0);
                // 使用数据库中的实际评分数据
                initialStats.put("rate", product.getRate() != null ? product.getRate() : 0.0f);
            } else {
                // 如果找不到商品，使用默认值
                initialStats.put("sales", 0);
                initialStats.put("rate", 0.0f);
            }

            initialStats.put("clicks", 0); // 点击量只能从0开始累积
            initialStats.put("initialized", true);

            redisTemplate.opsForHash().putAll(statsKey, initialStats);
        }
    }

    /**
     * 更新商品的热度分数
     */
    private void updateHotScore(Integer productId) {
        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        // 获取统计数据
        Map<Object, Object> stats = redisTemplate.opsForHash().entries(statsKey);
        if (stats.isEmpty()) return;

        Integer sales = ((Number) stats.getOrDefault("sales", 0)).intValue();
        Integer clicks = ((Number) stats.getOrDefault("clicks", 0)).intValue();
        Float rate = ((Number) stats.getOrDefault("rate", 0.0f)).floatValue();

        // 计算热度分数
        double hotScore = sales * SALES_WEIGHT + clicks * CLICKS_WEIGHT + rate * RATE_WEIGHT;

        // 更新ZSET中的分数
        redisTemplate.opsForZSet().add(HOT_PRODUCTS_KEY, productId.toString(), hotScore);
    }

    /**
     * 初始化商品统计数据（如果还没有初始化）
     */
    private void initializeProductStatsIfNeeded(Integer productId) {
        String statsKey = HOT_PRODUCT_STATS_PREFIX + productId;

        if (!redisTemplate.opsForHash().hasKey(statsKey, "initialized")) {
            initializeProductStats(productId);
        }
    }
}
