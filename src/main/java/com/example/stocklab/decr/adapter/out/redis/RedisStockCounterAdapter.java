package com.example.stocklab.decr.adapter.out.redis;

import com.example.stocklab.decr.application.port.out.StockCounterPort;
import com.example.stocklab.lab.Timeline;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** stock:product:{id} 키 하나에 남은 수량을 둡니다. */
@Component
public class RedisStockCounterAdapter implements StockCounterPort {

    private final StringRedisTemplate redis;
    private final Timeline timeline;

    public RedisStockCounterAdapter(StringRedisTemplate redis, Timeline timeline) {
        this.redis = redis;
        this.timeline = timeline;
    }

    public static String key(long productId) {
        return "stock:product:" + productId;
    }

    @Override
    public void set(long productId, int stock) {
        redis.opsForValue().set(key(productId), String.valueOf(stock));
    }

    @Override
    public long decrement(long productId) {
        Long left = redis.opsForValue().decrement(key(productId));   // DECR. 키가 없으면 0 에서 빼서 -1
        timeline.log("DECR " + key(productId) + " → " + left + (left < 0 ? " (0 보다 작음 = 품절)" : ""));
        return left;
    }

    @Override
    public void increment(long productId) {
        Long now = redis.opsForValue().increment(key(productId));
        timeline.log("INCR " + key(productId) + " → " + now + " (되돌리기)");
    }
}
