package com.travel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 真实天气（模块 5 用到的外部服务之一）。
 *
 * <p>按顺序试两个免费源，都不需要申请 key：</p>
 * <ol>
 *   <li><b>国内源</b> t.weather.itboy.net：按城市码查，能直连；</li>
 *   <li><b>国外源</b> Open-Meteo：按经纬度查，国内网络经常连不上，做兜底。</li>
 * </ol>
 *
 * <p>两个都失败就返回 null，调用方回退到演示文案并标注「未接真实天气」，
 * 绝不把编的天气当真实数据返回。</p>
 */
@Component
public class WeatherClient {

    private static final Logger log = LoggerFactory.getLogger(WeatherClient.class);

    /** 只给演示城市留了城市码；别的城市走 Open-Meteo */
    private static final Map<String, String> CITY_CODE = new HashMap<>();

    static {
        CITY_CODE.put("成都", "101270101");
        CITY_CODE.put("西安", "101110101");
        CITY_CODE.put("北京", "101010100");
        CITY_CODE.put("上海", "101020100");
        CITY_CODE.put("广州", "101280101");
        CITY_CODE.put("深圳", "101280601");
        CITY_CODE.put("杭州", "101210101");
        CITY_CODE.put("重庆", "101040100");
        CITY_CODE.put("武汉", "101200101");
        CITY_CODE.put("南京", "101190101");
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final ObjectMapper json = new ObjectMapper();

    /** 每天最多对外请求几次（模块 10 的「调用额度管理」）。超过当天就不再联网，直接用演示文案 */
    @org.springframework.beans.factory.annotation.Value("${app.weather.daily-limit:200}")
    private int dailyLimit;

    private final java.util.concurrent.atomic.AtomicInteger usedToday =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private volatile java.time.LocalDate usageDate = java.time.LocalDate.now();

    /** 拿一次调用额度，返回 false 表示今天用完了 */
    private synchronized boolean takeQuota() {
        java.time.LocalDate today = java.time.LocalDate.now();
        if (!today.equals(usageDate)) {
            usageDate = today;
            usedToday.set(0);
        }
        if (usedToday.get() >= dailyLimit) {
            log.warn("今日天气接口调用额度已用完（{} 次），改为使用演示文案", dailyLimit);
            return false;
        }
        usedToday.incrementAndGet();
        return true;
    }

    /** 今天已经调了几次 / 上限多少，给后台看 */
    public Map<String, Object> quotaStatus() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("date", usageDate.toString());
        m.put("used", usedToday.get());
        m.put("limit", dailyLimit);
        return m;
    }

    /**
     * 查未来几天天气。
     *
     * @param cityName 城市名，用来查国内源的城市码
     * @param lat      纬度，国内源查不到时用
     * @param lng      经度，国内源查不到时用
     * @return null 表示这次没拿到真实数据；拿到时返回 {text, days, source}
     */
    public Map<String, Object> forecast(String cityName, Double lat, Double lng, int days) {
        int span = Math.min(Math.max(days, 1), 7);

        if (!takeQuota()) {
            return null;
        }
        Map<String, Object> domestic = domestic(cityName, span);
        if (domestic != null) {
            return domestic;
        }
        return openMeteo(lat, lng, span);
    }

    /** 国内源：t.weather.itboy.net，返回里带 data.forecast 数组 */
    private Map<String, Object> domestic(String cityName, int span) {
        String code = cityName == null ? null : CITY_CODE.get(cityName);
        if (code == null) {
            return null;
        }
        String url = "http://t.weather.itboy.net/api/weather/city/" + code;
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                return null;
            }
            JsonNode arr = json.readTree(resp.body()).path("data").path("forecast");
            if (!arr.isArray() || arr.size() == 0) {
                return null;
            }
            List<Map<String, Object>> list = new ArrayList<>();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(span, arr.size()); i++) {
                JsonNode one = arr.get(i);
                String ymd = one.path("ymd").asText("");
                String type = one.path("type").asText("");
                int high = number(one.path("high").asText(""));
                int low = number(one.path("low").asText(""));

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", ymd);
                m.put("text", type);
                m.put("max", high);
                m.put("min", low);
                list.add(m);

                if (i > 0) {
                    sb.append("；");
                }
                sb.append(ymd.length() >= 10 ? ymd.substring(5) : ymd).append(" ")
                        .append(type).append(" ").append(low).append("~").append(high).append("℃");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("text", sb.toString());
            out.put("days", list);
            out.put("source", "天气网免费接口");
            log.info("国内天气源调用成功，{} 天", list.size());
            return out;
        } catch (Exception e) {
            log.warn("国内天气源调用失败：{}", e.toString());
            return null;
        }
    }

    /** 国外源：Open-Meteo，按经纬度查，不需要 key */
    private Map<String, Object> openMeteo(Double lat, Double lng, int span) {
        if (lat == null || lng == null) {
            return null;
        }
        String url = "https://api.open-meteo.com/v1/forecast"
                + "?latitude=" + lat + "&longitude=" + lng
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + "&timezone=Asia%2FShanghai&forecast_days=" + span;
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                return null;
            }
            JsonNode daily = json.readTree(resp.body()).path("daily");
            JsonNode dates = daily.path("time");
            if (!dates.isArray() || dates.size() == 0) {
                return null;
            }
            List<Map<String, Object>> list = new ArrayList<>();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < dates.size(); i++) {
                String date = dates.get(i).asText();
                int code = daily.path("weather_code").path(i).asInt(0);
                int max = (int) Math.round(daily.path("temperature_2m_max").path(i).asDouble());
                int min = (int) Math.round(daily.path("temperature_2m_min").path(i).asDouble());
                String desc = weatherText(code);

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", date);
                m.put("text", desc);
                m.put("max", max);
                m.put("min", min);
                list.add(m);

                if (i > 0) {
                    sb.append("；");
                }
                sb.append(date.length() >= 10 ? date.substring(5) : date).append(" ")
                        .append(desc).append(" ").append(min).append("~").append(max).append("℃");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("text", sb.toString());
            out.put("days", list);
            out.put("source", "Open-Meteo 免费接口");
            return out;
        } catch (Exception e) {
            log.warn("天气接口调用失败，改用演示数据：{}", e.toString());
            return null;
        }
    }

    /** "高温 18℃" 这种字符串里抠出数字 */
    private int number(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '-' || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        try {
            return sb.length() == 0 ? 0 : Integer.parseInt(sb.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** WMO 天气码转中文 */
    private String weatherText(int code) {
        if (code == 0) {
            return "晴";
        }
        if (code <= 2) {
            return "多云";
        }
        if (code == 3) {
            return "阴";
        }
        if (code == 45 || code == 48) {
            return "有雾";
        }
        if (code >= 51 && code <= 57) {
            return "毛毛雨";
        }
        if (code >= 61 && code <= 67) {
            return "下雨";
        }
        if (code >= 71 && code <= 77) {
            return "下雪";
        }
        if (code >= 80 && code <= 82) {
            return "阵雨";
        }
        if (code == 85 || code == 86) {
            return "阵雪";
        }
        if (code >= 95) {
            return "雷阵雨";
        }
        return "多云";
    }
}
