package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.service.ApiStatisticsService;
import com.example.tomatomall.vo.statistics.ApiStatisticsVO;
import com.example.tomatomall.vo.statistics.ApiRankingVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * API统计服务实现类
 */
@Service
public class ApiStatisticsServiceImpl implements ApiStatisticsService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    // Redis Key常量
    private static final String API_STATS_KEY = "api:stats";
    private static final String API_RANKING_KEY = "api:ranking";
    private static final int DATA_RETENTION_DAYS = 30;

    @Override
    public void recordApiCall(String controller, String method, boolean success,
                             long duration, Integer userId) {
        String apiKey = controller + "." + method;
        String today = LocalDate.now().toString();

        // Hash Key: 日期:API名称
        String hashKey = today + ":" + apiKey;

        // 原子性更新统计信息
        String fullStatsKey = API_STATS_KEY + ":" + hashKey;
        redisTemplate.opsForHash().increment(fullStatsKey, "totalCalls", 1);
        redisTemplate.opsForHash().increment(fullStatsKey, "totalDuration", duration);

        if (success) {
            redisTemplate.opsForHash().increment(fullStatsKey, "successCalls", 1);
        } else {
            redisTemplate.opsForHash().increment(fullStatsKey, "errorCalls", 1);
        }

        // 更新访问量排行榜
        String rankingKey = API_RANKING_KEY + ":" + today;
        redisTemplate.opsForZSet().incrementScore(rankingKey, apiKey, 1);

        // 设置过期时间
        redisTemplate.expire(fullStatsKey, DATA_RETENTION_DAYS, TimeUnit.DAYS);
        redisTemplate.expire(rankingKey, DATA_RETENTION_DAYS, TimeUnit.DAYS);
    }

    @Override
    public ApiStatisticsVO getApiStatistics(String date, String apiKey) {
        String hashKey = date + ":" + apiKey;
        String fullStatsKey = API_STATS_KEY + ":" + hashKey;

        Map<Object, Object> stats = redisTemplate.opsForHash().entries(fullStatsKey);
        if (stats.isEmpty()) {
            return null;
        }

        return convertToApiStatisticsVO(apiKey, stats, date);
    }

    @Override
    public List<ApiStatisticsVO> getTopApisByCalls(String date, int limit) {
        String rankingKey = API_RANKING_KEY + ":" + date;

        // 获取访问量前N的API
        Set<ZSetOperations.TypedTuple<Object>> ranking =
            redisTemplate.opsForZSet().reverseRangeWithScores(rankingKey, 0, limit - 1);

        List<ApiStatisticsVO> result = new ArrayList<>();
        if (ranking != null) {
            for (ZSetOperations.TypedTuple<Object> tuple : ranking) {
                String apiKey = (String) tuple.getValue();
                Double score = tuple.getScore();
                if (apiKey != null && score != null) {
                    ApiStatisticsVO stats = getApiStatistics(date, apiKey);
                    if (stats != null) {
                        result.add(stats);
                    }
                }
            }
        }

        return result;
    }

    @Override
    public List<ApiRankingVO> getApiRanking(String date, int topN) {
        String rankingKey = API_RANKING_KEY + ":" + date;

        Set<ZSetOperations.TypedTuple<Object>> ranking =
            redisTemplate.opsForZSet().reverseRangeWithScores(rankingKey, 0, topN - 1);

        List<ApiRankingVO> result = new ArrayList<>();
        if (ranking == null || ranking.isEmpty()) {
            return result;
        }

        int rank = 1;
        Double maxScore = null;

        // 获取最高分用于计算百分比
        ZSetOperations.TypedTuple<Object> firstTuple = ranking.iterator().next();
        if (firstTuple != null) {
            maxScore = firstTuple.getScore();
        }

        for (ZSetOperations.TypedTuple<Object> tuple : ranking) {
            String apiName = (String) tuple.getValue();
            Double score = tuple.getScore();

            if (apiName != null && score != null) {
                Long calls = score.longValue();
                Double percentage = maxScore != null && maxScore > 0 ?
                    (calls.doubleValue() / maxScore) * 100 : 100.0;

                ApiRankingVO rankingVO = new ApiRankingVO(apiName, calls, rank, percentage, date);
                result.add(rankingVO);
                rank++;
            }
        }

        return result;
    }

    @Override
    public List<ApiStatisticsVO> getApiStatisticsSummary(String startDate, String endDate) {
        // 这里可以实现日期范围内的汇总统计
        // 为简化实现，我们返回最近一天的数据
        return getTopApisByCalls(endDate, 20);
    }

    /**
     * 将Redis Hash数据转换为ApiStatisticsVO
     */
    private ApiStatisticsVO convertToApiStatisticsVO(String apiKey, Map<Object, Object> stats, String date) {
        Long totalCalls = getLongValue(stats.get("totalCalls"));
        Long successCalls = getLongValue(stats.get("successCalls"));
        Long errorCalls = getLongValue(stats.get("errorCalls"));
        Long totalDuration = getLongValue(stats.get("totalDuration"));

        return new ApiStatisticsVO(apiKey, totalCalls, successCalls, errorCalls, totalDuration, date);
    }

    /**
     * 安全地将Object转换为Long
     */
    private Long getLongValue(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return 0L;
            }
        }
        return 0L;
    }
}
