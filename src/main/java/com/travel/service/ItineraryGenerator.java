package com.travel.service;

import com.travel.model.FoodShop;
import com.travel.model.HotelZone;
import com.travel.model.Plan;
import com.travel.model.PlanDay;
import com.travel.model.PlanItem;
import com.travel.model.Spot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能行程生成（模块 3 的核心算法）。
 *
 * <p>这不是调大模型的「黑盒」，而是一套能在答辩时用白板讲清楚的基础算法，
 * 分 5 步：</p>
 *
 * <ol>
 *   <li><b>筛</b>：取该城市所有上架景点，按用户偏好标签打分（每命中一个标签 +10 分）；</li>
 *   <li><b>分天</b>：按节奏决定每天去几个（轻松 2 个 / 标准 3 个 / 紧凑 4 个）；</li>
 *   <li><b>顺路</b>：同一天内用「最近邻」排序，从离酒店区最近的景点出发，每次挑最近的下一站；</li>
 *   <li><b>排时间</b>：9:00 出发，每个景点 = 建议游玩时长 + 通勤时间，午餐/晚餐插在饭点；</li>
 *   <li><b>算钱</b>：门票 + 餐饮 + 住宿 + 交通 四块分开算，超预算时如实说明，不硬凑。</li>
 * </ol>
 *
 * <p>所有输入都来自数据库里的演示数据（application.yml 里 app.demo-mode=true 时会说明这一点），
 * 不假装是真实地图或真实大模型返回。</p>
 */
@Component
public class ItineraryGenerator {

    /** 步行 4km/h，城市内景点之间默认按步行 + 公交混合估算 */
    private static final double WALK_SPEED_KMH = 4.0;
    private static final double TRANSIT_SPEED_KMH = 15.0;
    /** 步行 1 公里以内就走路，否则算公交 */
    private static final double WALK_LIMIT_KM = 1.0;
    /** 每天最早 9:00 出发 */
    private static final int START_HOUR = 9;
    private static final int LUNCH_HOUR = 12;
    private static final int DINNER_HOUR = 18;

    /** 离住宿区超过这个直线距离就算「远郊景点」，单独占一天（比如西安兵马俑） */
    private static final double FAR_SPOT_KM = 25;

    /**
     * 生成一份完整行程。
     *
     * @param req   用户填的需求
     * @param spots 该城市全部上架景点（至少 1 个）
     * @param foods 该城市美食店铺
     * @param hotels 该城市住宿区域
     */
    public Generated generate(GenerateRequest req, List<Spot> spots, List<FoodShop> foods, List<HotelZone> hotels) {
        if (spots == null || spots.isEmpty()) {
            throw new IllegalArgumentException("该城市还没有可上架的景点，请先去后台补充资源");
        }
        // 1. 按策略排序：默认按偏好打分，候选方案对比时会换成「顺路优先」「省钱优先」
        List<Spot> ranked = rankSpots(spots, req.getTags(), req.getStrategy(), hotels);
        int perDay = perDayCount(req.getPace());

        // 2. 分天
        List<List<Spot>> daySpots = new ArrayList<>();

        // 先把「远郊景点」挑出来单独占一天。
        // 比如西安的兵马俑离市区 35 公里，去一趟路上就两个多小时；
        // 要是同一天又跑城墙又跑兵马俑，晚饭能拖到晚上八九点，排出来的行程根本没法用。
        // 判断标准：离住宿区直线距离 25 公里以上。最多占 days-1 天，至少留一天给市区。
        List<Spot> farAway = new ArrayList<>();
        List<Spot> nearBy = new ArrayList<>();
        if (!hotels.isEmpty() && hotels.get(0).getLat() != null) {
            Double hLat = hotels.get(0).getLat();
            Double hLng = hotels.get(0).getLng();
            for (Spot s : ranked) {
                if (distance(hLat, hLng, s.getLat(), s.getLng()) >= FAR_SPOT_KM) {
                    farAway.add(s);
                } else {
                    nearBy.add(s);
                }
            }
        } else {
            nearBy.addAll(ranked);
        }
        int farDays = Math.min(farAway.size(), Math.max(0, req.getDays() - 1));
        if (farAway.size() > farDays) {
            // 多出来的远郊景点放回市区那一堆里，免得被悄悄丢掉
            nearBy.addAll(farAway.subList(farDays, farAway.size()));
            farAway = new ArrayList<>(farAway.subList(0, farDays));
        }
        int nearDays = req.getDays() - farDays;

        // 规则算法：先算总共排得下几个，再平均摊到市区的那几天
        // 这样不会出现「前两天排满、最后一天只剩一个景点」的情况
        int totalSpots = Math.min(nearBy.size(), nearDays * perDay);
        int base = nearDays == 0 ? 0 : totalSpots / nearDays;
        int extra = nearDays == 0 ? 0 : totalSpots % nearDays;
        int cursor = 0;
        for (int d = 0; d < req.getDays(); d++) {
            List<Spot> today = new ArrayList<>();
            if (d >= nearDays) {
                // 远郊那天：只排这一个景点，路上时间也算进去，不再塞市区的点
                today.add(farAway.get(d - nearDays));
            } else {
                int take = base + (d < extra ? 1 : 0);
                for (int k = 0; k < take; k++) {
                    today.add(nearBy.get(cursor++));
                }
                // 景点不够时，允许重复使用（如实标注，不假装资源无限）
                if (today.isEmpty() && !nearBy.isEmpty()) {
                    today.add(nearBy.get(0));
                }
            }
            daySpots.add(today);
        }

        // 3. 每天内部按最近邻排序，再排出时间轴
        Plan plan = new Plan();
        plan.setCityId(req.getCityId());
        plan.setFromCity(req.getFromCity());
        plan.setStartDate(req.getStartDate());
        plan.setDays(req.getDays());
        plan.setPeople(req.getPeople());
        plan.setPace(req.getPace());
        plan.setTags(req.getTags());
        plan.setBudgetTotal(req.getBudgetTotal());
        plan.setStatus("DRAFT");
        plan.setSource("RULE");

        List<PlanDay> days = new ArrayList<>();
        List<PlanItem> items = new ArrayList<>();
        BigDecimal ticketSum = BigDecimal.ZERO;
        BigDecimal foodSum = BigDecimal.ZERO;
        int foodIndex = 0;

        for (int d = 0; d < daySpots.size(); d++) {
            List<Spot> today = nearestNeighbourOrder(daySpots.get(d), hotels);
            PlanDay pd = new PlanDay();
            pd.setDayIndex(d + 1);
            pd.setPlanDate(req.getStartDate().plusDays(d));
            days.add(pd);

            int clock = START_HOUR * 60;   // 用「当天第几分钟」算时间，比 LocalTime 好加减
            int seq = 1;
            Spot prev = null;
            // 当天第一站也要算「从住宿区过去」的通勤。
            // 不算的话，兵马俑这种远郊景点会显示「09:00 就到了」，明显不对。
            Double startLat = hotels.isEmpty() ? null : hotels.get(0).getLat();
            Double startLng = hotels.isEmpty() ? null : hotels.get(0).getLng();
            boolean hasLunch = false;      // 这一天有没有吃上午饭
            for (Spot s : today) {
                int transportMinutes = 0;
                String transportMode = "步行";
                if (prev != null) {
                    transportMinutes = travelMinutes(prev.getLat(), prev.getLng(), s.getLat(), s.getLng());
                    transportMode = travelMode(prev.getLat(), prev.getLng(), s.getLat(), s.getLng());
                } else if (startLat != null) {
                    transportMinutes = travelMinutes(startLat, startLng, s.getLat(), s.getLng());
                    transportMode = travelMode(startLat, startLng, s.getLat(), s.getLng());
                }

                // 走到这里差不多是饭点：就按「上一站 → 饭店 → 景点」排，
                // 前半段走到饭店、吃一个小时、再从饭店走去景点，三段都算进时间轴，
                // 不然「吃完直接出现在景点」会留下一个对不上的通勤时间。
                //
                // 两种情形都算该吃饭了：
                //   1) 走到景点正好是 12:00~13:30 —— 先吃饭再逛；
                //   2) 出发时已经过 12 点，而走到下一个景点要磨到 13:30 以后（比如去远郊的兵马俑）
                //      —— 这时候别硬赶路，先在附近吃完再走，否则午饭会被挤到下午甚至晚上。
                int arriveAt = clock + transportMinutes;
                boolean lunchTime = !foods.isEmpty() && !hasLunch
                        && ((arriveAt >= LUNCH_HOUR * 60 && arriveAt < LUNCH_HOUR * 60 + 90)
                            || (clock >= LUNCH_HOUR * 60 && clock < 15 * 60));
                if (lunchTime) {
                    FoodShop f = foods.get(foodIndex++ % foods.size());
                    int toMeal;
                    if (prev != null) {
                        toMeal = travelMinutes(prev.getLat(), prev.getLng(), f.getLat(), f.getLng());
                    } else if (startLat != null) {
                        toMeal = travelMinutes(startLat, startLng, f.getLat(), f.getLng());
                    } else {
                        toMeal = 0;
                    }
                    clock += toMeal;
                    PlanItem meal = mealItem(f, req.getPeople(), d + 1, seq++, clock, "午餐");
                    meal.setTransportMinutes(toMeal);
                    meal.setTransportMode(prev == null ? "起点"
                            : travelMode(prev.getLat(), prev.getLng(), f.getLat(), f.getLng()));
                    items.add(meal);
                    hasLunch = true;
                    clock += meal.getDurationMinutes();
                    // 从饭店出发去景点，这一段重新算
                    transportMinutes = travelMinutes(f.getLat(), f.getLng(), s.getLat(), s.getLng());
                    transportMode = travelMode(f.getLat(), f.getLng(), s.getLat(), s.getLng());
                    clock += transportMinutes;
                } else {
                    clock += transportMinutes;
                }

                int stay = s.getSuggestMinutes() == null ? 90 : s.getSuggestMinutes();
                PlanItem item = new PlanItem();
                item.setDayIndex(d + 1);
                item.setSeq(seq++);
                item.setSpotId(s.getId());
                item.setSpotName(s.getName());
                item.setStartTime(minutesToTime(clock));
                item.setEndTime(minutesToTime(clock + stay));
                item.setDurationMinutes(stay);
                item.setTransportMode(prev == null ? "起点" : transportMode);
                item.setTransportMinutes(transportMinutes);
                item.setLocked(0);
                item.setLat(s.getLat());
                item.setLng(s.getLng());
                item.setTags(s.getTags());
                items.add(item);

                clock += stay;
                if (s.getTicketPrice() != null) {
                    ticketSum = ticketSum.add(s.getTicketPrice());
                }
                prev = s;
            }

            // 景点都在上午就逛完了，中午那顿还没着落，补一顿
            if (!hasLunch && !foods.isEmpty()) {
                int lunchClock = Math.max(LUNCH_HOUR * 60, clock + 15);
                PlanItem lunch = mealItem(foods.get(foodIndex++ % foods.size()), req.getPeople(),
                        d + 1, seq++, lunchClock, "午餐");
                items.add(lunch);
                clock = lunchClock + lunch.getDurationMinutes();
            }

            // 晚餐
            if (!foods.isEmpty()) {
                int dinnerClock = Math.max(clock + 30, DINNER_HOUR * 60);
                PlanItem dinner = mealItem(foods.get(foodIndex++ % foods.size()), req.getPeople(),
                        d + 1, seq++, dinnerClock, "晚餐");
                items.add(dinner);
                clock = dinnerClock + dinner.getDurationMinutes();
            }

            pd.setNote("第 " + (d + 1) + " 天共 " + today.size() + " 个景点，预计 "
                    + minutesToTime(clock) + " 结束");
        }

        // 5. 预算：按人均单价 × 人数累加，住宿按「晚数 = 天数 - 1」
        BigDecimal ticket = ticketSum.multiply(BigDecimal.valueOf(req.getPeople()));
        BigDecimal foodPerMeal = foods.isEmpty() ? new BigDecimal("60")
                : foods.stream().map(f -> f.getPerCapita() == null ? new BigDecimal("60") : f.getPerCapita())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(foods.size()), 2, RoundingMode.HALF_UP);
        foodSum = foodPerMeal.multiply(BigDecimal.valueOf(req.getPeople()))
                .multiply(BigDecimal.valueOf(req.getDays() * 2L));
        BigDecimal hotelPrice = hotels.isEmpty() ? new BigDecimal("300")
                : hotels.get(0).getAvgPrice() == null ? new BigDecimal("300") : hotels.get(0).getAvgPrice();
        int nights = Math.max(0, req.getDays() - 1);
        BigDecimal hotel = hotelPrice.multiply(BigDecimal.valueOf(nights))
                .multiply(BigDecimal.valueOf(Math.max(1, req.getPeople() / 2)));   // 两人一间
        BigDecimal transport = new BigDecimal("30")
                .multiply(BigDecimal.valueOf(req.getPeople()))
                .multiply(BigDecimal.valueOf(req.getDays()));

        plan.setBudgetTicket(ticket);
        plan.setBudgetFood(foodSum);
        plan.setBudgetHotel(hotel);
        plan.setBudgetTransport(transport);
        // 用户没填总预算时，用四项之和兜底
        BigDecimal total = req.getBudgetTotal() == null || req.getBudgetTotal().signum() <= 0
                ? ticket.add(foodSum).add(hotel).add(transport)
                : req.getBudgetTotal();
        plan.setBudgetTotal(total);

        String reason = buildReason(ranked.size(), perDay, ticket.add(foodSum).add(hotel).add(transport), total,
                foods.size(), req);
        plan.setReason(reason);

        Generated g = new Generated();
        g.setPlan(plan);
        g.setDays(days);
        g.setItems(items);
        return g;
    }

    /** 偏好打分：命中标签 +10；命中人群标签再 +5 */
    /**
     * 给景点排序。三种策略对应模块 3「一次生成多个候选方案」的对比：
     * PREFERENCE 按偏好标签打分（默认，命中一个标签 +10 分）；
     * DISTANCE  按离第一个住宿区的距离从近到远，少跑路；
     * BUDGET    按门票从便宜到贵，省门票钱。
     */
    private List<Spot> rankSpots(List<Spot> spots, String preferenceTags, String strategy,
                                 List<HotelZone> hotels) {
        List<Spot> copy = new ArrayList<>(spots);
        String s = strategy == null ? "PREFERENCE" : strategy.toUpperCase();

        if ("BUDGET".equals(s)) {
            copy.sort(Comparator.comparing(
                            (Spot x) -> x.getTicketPrice() == null ? BigDecimal.ZERO : x.getTicketPrice())
                    .thenComparing(x -> x.getSortNo() == null ? 0 : x.getSortNo()));
            return copy;
        }

        if ("DISTANCE".equals(s)) {
            Double hLat = hotels.isEmpty() ? null : hotels.get(0).getLat();
            Double hLng = hotels.isEmpty() ? null : hotels.get(0).getLng();
            if (hLat != null && hLng != null) {
                copy.sort(Comparator.comparingDouble(
                        x -> distance(hLat, hLng, x.getLat(), x.getLng())));
                return copy;
            }
            // 没有坐标就退化成按排序号
            copy.sort(Comparator.comparingInt(x -> x.getSortNo() == null ? 0 : x.getSortNo()));
            return copy;
        }

        List<String> wants = splitTags(preferenceTags);
        Map<Long, Integer> score = new LinkedHashMap<>();
        for (Spot s2 : copy) {
            int sc = 0;
            List<String> own = splitTags(s2.getTags());
            for (String w : wants) {
                if (own.contains(w)) {
                    sc += 10;
                }
            }
            score.put(s2.getId(), sc);
        }
        copy.sort(Comparator.comparingInt((Spot x) -> score.getOrDefault(x.getId(), 0)).reversed()
                .thenComparing(x -> x.getSortNo() == null ? 0 : x.getSortNo()));
        return copy;
    }

    /**
     * 偏好匹配度：这些景点里有多少个命中了用户选的标签，返回 0~100 的百分比。
     * 用户在候选方案对比页上看的「匹配度 xx%」就是这个数。
     */
    public static int matchRate(List<Spot> spots, String preferenceTags) {
        if (spots == null || spots.isEmpty()) {
            return 0;
        }
        List<String> wants = splitTags(preferenceTags);
        if (wants.isEmpty()) {
            return 0;
        }
        int hit = 0;
        for (Spot s : spots) {
            List<String> own = splitTags(s.getTags());
            for (String w : wants) {
                if (own.contains(w)) {
                    hit++;
                    break;
                }
            }
        }
        return Math.round(hit * 100.0f / spots.size());
    }

    /** 同一天内找最短路线：从离住宿区域最近的点出发，每次挑离当前最近的下一站 */
    private List<Spot> nearestNeighbourOrder(List<Spot> today, List<HotelZone> hotels) {
        if (today.size() <= 1) {
            return today;
        }
        List<Spot> remain = new ArrayList<>(today);
        List<Spot> ordered = new ArrayList<>();
        // 起点：离酒店区最近的景点
        Spot start = remain.get(0);
        if (!hotels.isEmpty() && hotels.get(0).getLat() != null) {
            double best = Double.MAX_VALUE;
            for (Spot s : remain) {
                double d = distance(hotels.get(0).getLat(), hotels.get(0).getLng(),
                        s.getLat(), s.getLng());
                if (d < best) {
                    best = d;
                    start = s;
                }
            }
        }
        ordered.add(start);
        remain.remove(start);
        while (!remain.isEmpty()) {
            Spot last = ordered.get(ordered.size() - 1);
            Spot next = remain.get(0);
            double best = Double.MAX_VALUE;
            for (Spot s : remain) {
                double d = haversine(last, s);
                if (d < best) {
                    best = d;
                    next = s;
                }
            }
            ordered.add(next);
            remain.remove(next);
        }
        return ordered;
    }

    private PlanItem mealItem(FoodShop f, int people, int dayIndex, int seq, int clock, String label) {
        PlanItem item = new PlanItem();
        item.setDayIndex(dayIndex);
        item.setSeq(seq);
        item.setSpotName(f.getName() + "（" + label + "）");
        item.setStartTime(minutesToTime(clock));
        item.setEndTime(minutesToTime(clock + 60));
        item.setDurationMinutes(60);
        item.setTransportMode("步行");
        item.setTransportMinutes(0);
        item.setLocked(0);
        item.setLat(f.getLat());
        item.setLng(f.getLng());
        item.setTags(f.getDish());
        item.setSpotId(null);
        item.setRemark("人均 " + (f.getPerCapita() == null ? "60" : f.getPerCapita().toPlainString()) + " 元");
        return item;
    }

    private String buildReason(int spotCount, int perDay, BigDecimal est, BigDecimal budget,
                               int foodCount, GenerateRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("生成依据：").append(req.getDays()).append(" 天，每天按「").append(req.getPace())
                .append("」节奏排 ").append(perDay).append(" 个景点；")
                .append("城市内共 ").append(spotCount).append(" 个上架景点，按你的偏好标签「")
                .append(req.getTags() == null ? "未填写" : req.getTags()).append("」优先挑选；")
                .append("同一天内按距离最近优先排序，减少来回跑；")
                .append("午餐、晚餐从 ").append(foodCount).append(" 家美食店里按顺序安排。");
        // 出发地：平台没有接车票机票查询，只能老实说明这一块不算在里面
        if (req.getFromCity() != null && !req.getFromCity().trim().isEmpty()) {
            sb.append("从「").append(req.getFromCity().trim())
                    .append("」出发，下面的花费只算落地之后在城市里的门票、吃饭、住宿和市内交通，")
                    .append("往返大交通（高铁/机票）请另外加。");
        }
        if (budget != null && budget.signum() > 0) {
            sb.append("预估总花费约 ").append(est.setScale(0, RoundingMode.HALF_UP)).append(" 元，");
            if (est.compareTo(budget) > 0) {
                sb.append("已超出你填的预算 ").append(budget.setScale(0, RoundingMode.HALF_UP))
                        .append(" 元，建议减少天数或换成免费景点。");
            } else {
                sb.append("在预算 ").append(budget.setScale(0, RoundingMode.HALF_UP)).append(" 元以内。");
            }
        }
        return sb.toString();
    }

    private int perDayCount(String pace) {
        if ("轻松".equals(pace)) {
            return 2;
        }
        if ("紧凑".equals(pace)) {
            return 4;
        }
        return 3;
    }

    private static List<String> splitTags(String tags) {
        List<String> list = new ArrayList<>();
        if (tags == null || tags.isBlank()) {
            return list;
        }
        for (String t : tags.split("[,，;；\\s]+")) {
            if (!t.isBlank()) {
                list.add(t.trim());
            }
        }
        return list;
    }

    /** 两个坐标之间要花多少分钟：1 公里以内走路，超过就坐公交（编辑时重排时间也用它） */
    public static int travelMinutes(Double lat1, Double lng1, Double lat2, Double lng2) {
        double km = distance(lat1, lng1, lat2, lng2);
        double speed = km > WALK_LIMIT_KM ? TRANSIT_SPEED_KMH : WALK_SPEED_KMH;
        return Math.max(5, (int) Math.round(km / speed * 60));
    }

    /** 这段路该写走路还是公交 */
    public static String travelMode(Double lat1, Double lng1, Double lat2, Double lng2) {
        return distance(lat1, lng1, lat2, lng2) > WALK_LIMIT_KM ? "公交" : "步行";
    }

    /** 两个景点之间的球面距离（公里），足够城市内估算用 */
    private static double haversine(Spot a, Spot b) {
        return distance(a.getLat(), a.getLng(), b.getLat(), b.getLng());
    }

    private static double distance(Double lat1, Double lng1, Double lat2, Double lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return 2.0;   // 没有坐标时按 2 公里估
        }
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    private static String minutesToTime(int minutes) {
        int m = ((minutes % 1440) + 1440) % 1440;
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    // ---------------- 输入 / 输出 ----------------

    /** 生成请求（页面表单映射过来） */
    public static class GenerateRequest {
        private Long cityId;
        private String fromCity;
        private LocalDate startDate;
        private Integer days = 3;
        private Integer people = 2;
        private BigDecimal budgetTotal;
        private String tags;
        private String pace = "标准";
        /** 排序策略：PREFERENCE / DISTANCE / BUDGET，候选方案对比时用 */
        private String strategy = "PREFERENCE";

        public Long getCityId() { return cityId; }
        public void setCityId(Long cityId) { this.cityId = cityId; }
        public String getFromCity() { return fromCity; }
        public void setFromCity(String fromCity) { this.fromCity = fromCity; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public Integer getDays() { return days; }
        public void setDays(Integer days) { this.days = days; }
        public Integer getPeople() { return people; }
        public void setPeople(Integer people) { this.people = people; }
        public BigDecimal getBudgetTotal() { return budgetTotal; }
        public void setBudgetTotal(BigDecimal budgetTotal) { this.budgetTotal = budgetTotal; }
        public String getTags() { return tags; }
        public void setTags(String tags) { this.tags = tags; }
        public String getPace() { return pace; }
        public void setPace(String pace) { this.pace = pace; }
        public String getStrategy() { return strategy; }
        public void setStrategy(String strategy) { this.strategy = strategy; }
    }

    /** 生成结果：一份方案头 + 每天的骨架 + 所有条目 */
    public static class Generated {
        private Plan plan;
        private List<PlanDay> days;
        private List<PlanItem> items;

        public Plan getPlan() { return plan; }
        public void setPlan(Plan plan) { this.plan = plan; }
        public List<PlanDay> getDays() { return days; }
        public void setDays(List<PlanDay> days) { this.days = days; }
        public List<PlanItem> getItems() { return items; }
        public void setItems(List<PlanItem> items) { this.items = items; }
    }
}
