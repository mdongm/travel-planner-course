package com.travel.service;

import com.travel.model.FoodShop;
import com.travel.model.HotelZone;
import com.travel.model.Plan;
import com.travel.model.PlanItem;
import com.travel.model.Spot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模块 3 智能行程生成的核心算法测试。
 *
 * <p>不启动 Spring、不连数据库，直接喂 Java 对象，所以跑得很快。
 * 测的是「生成出来的行程自己站不站得住」：每天有没有饭、时间有没有重叠、预算对不对得上。</p>
 */
class ItineraryGeneratorTest {

    private final ItineraryGenerator generator = new ItineraryGenerator();

    // ---------------- 造数据的小工具 ----------------

    private Spot spot(long id, String name, double lat, double lng, int minutes, String price, String tags) {
        Spot s = new Spot();
        s.setId(id);
        s.setCityId(1L);
        s.setName(name);
        s.setLat(lat);
        s.setLng(lng);
        s.setSuggestMinutes(minutes);
        s.setTicketPrice(new BigDecimal(price));
        s.setTags(tags);
        s.setStatus(1);
        return s;
    }

    private FoodShop food(long id, String name, double lat, double lng, String perCapita) {
        FoodShop f = new FoodShop();
        f.setId(id);
        f.setCityId(1L);
        f.setName(name);
        f.setLat(lat);
        f.setLng(lng);
        f.setPerCapita(new BigDecimal(perCapita));
        f.setStatus(1);
        return f;
    }

    private HotelZone hotel(String name, double lat, double lng, String avgPrice) {
        HotelZone h = new HotelZone();
        h.setId(1L);
        h.setCityId(1L);
        h.setName(name);
        h.setLat(lat);
        h.setLng(lng);
        h.setAvgPrice(new BigDecimal(avgPrice));
        h.setStatus(1);
        return h;
    }

    private ItineraryGenerator.GenerateRequest req(int days, int people, String budget, String tags) {
        ItineraryGenerator.GenerateRequest r = new ItineraryGenerator.GenerateRequest();
        r.setCityId(1L);
        r.setStartDate(LocalDate.of(2026, 12, 5));
        r.setDays(days);
        r.setPeople(people);
        r.setBudgetTotal(budget == null ? null : new BigDecimal(budget));
        r.setTags(tags);
        r.setPace("标准");
        return r;
    }

    private List<FoodShop> foods() {
        List<FoodShop> list = new ArrayList<>();
        list.add(food(1, "火锅店", 30.6600, 104.0600, "90"));
        list.add(food(2, "面馆", 30.6700, 104.0700, "30"));
        list.add(food(3, "小吃街", 30.6500, 104.0500, "50"));
        return list;
    }

    private List<HotelZone> hotels() {
        List<HotelZone> list = new ArrayList<>();
        list.add(hotel("春熙路商圈", 30.6600, 104.0800, "350"));
        return list;
    }

    /** "09:00" -> 540 */
    private int minutes(String hhmm) {
        String[] p = hhmm.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    // ---------------- 测试 ----------------

    @Test
    @DisplayName("三天行程：每天都有景点，且午饭晚饭都在")
    void everyDayHasSpotLunchAndDinner() {
        List<Spot> spots = new ArrayList<>();
        spots.add(spot(1, "宽窄巷子", 30.6690, 104.0550, 90, "0", "人文历史"));
        spots.add(spot(2, "武侯祠", 30.6450, 104.0470, 90, "50", "人文历史"));
        spots.add(spot(3, "锦里", 30.6460, 104.0480, 60, "0", "美食"));
        spots.add(spot(4, "杜甫草堂", 30.6600, 104.0280, 90, "50", "人文历史"));
        spots.add(spot(5, "熊猫基地", 30.7330, 104.1470, 180, "55", "自然风光"));
        spots.add(spot(6, "人民公园", 30.6570, 104.0570, 60, "0", "自然风光"));

        ItineraryGenerator.Generated g = generator.generate(req(3, 2, "4000", "人文历史"), spots, foods(), hotels());
        assertEquals(3, g.getDays().size());

        for (int day = 1; day <= 3; day++) {
            List<PlanItem> ofDay = new ArrayList<>();
            for (PlanItem it : g.getItems()) {
                if (it.getDayIndex() == day) {
                    ofDay.add(it);
                }
            }
            ofDay.sort((a, b) -> Integer.compare(a.getSeq(), b.getSeq()));

            long spotCount = ofDay.stream().filter(i -> i.getSpotId() != null).count();
            assertTrue(spotCount >= 1, "第 " + day + " 天至少要有一个景点");

            // 餐的 spot_id 是 null，名字是「店名（午餐）」这种格式
            boolean hasLunch = ofDay.stream().anyMatch(i -> i.getSpotId() == null
                    && i.getSpotName() != null && i.getSpotName().contains("午餐"));
            boolean hasDinner = ofDay.stream().anyMatch(i -> i.getSpotId() == null
                    && i.getSpotName() != null && i.getSpotName().contains("晚餐"));
            assertTrue(hasLunch, "第 " + day + " 天缺午饭");
            assertTrue(hasDinner, "第 " + day + " 天缺晚饭");

            // seq 从 1 开始连续 +1，前端拖拽和冲突检测都依赖这个顺序
            for (int i = 0; i < ofDay.size(); i++) {
                assertEquals(i + 1, ofDay.get(i).getSeq(), "第 " + day + " 天的序号应连续");
            }
        }
    }

    @Test
    @DisplayName("同一天里前后两项不重叠，且给足了通勤时间")
    void noTimeOverlapInsideADay() {
        List<Spot> spots = new ArrayList<>();
        spots.add(spot(1, "宽窄巷子", 30.6690, 104.0550, 120, "0", "人文历史"));
        spots.add(spot(2, "武侯祠", 30.6450, 104.0470, 120, "50", "人文历史"));
        spots.add(spot(3, "熊猫基地", 30.7330, 104.1470, 150, "55", "自然风光"));

        ItineraryGenerator.Generated g = generator.generate(req(1, 2, "3000", ""), spots, foods(), hotels());

        List<PlanItem> ofDay = new ArrayList<>();
        for (PlanItem it : g.getItems()) {
            if (it.getDayIndex() == 1) {
                ofDay.add(it);
            }
        }
        ofDay.sort((a, b) -> Integer.compare(a.getSeq(), b.getSeq()));

        for (int i = 1; i < ofDay.size(); i++) {
            PlanItem prev = ofDay.get(i - 1);
            PlanItem cur = ofDay.get(i);
            int gap = minutes(cur.getStartTime()) - minutes(prev.getEndTime());
            int need = cur.getTransportMinutes() == null ? 0 : cur.getTransportMinutes();
            assertTrue(gap >= need,
                    "第 " + i + " 项通勤只留了 " + gap + " 分钟，实际要 " + need + " 分钟");
        }
    }

    @Test
    @DisplayName("没填总预算时，总预算字段等于四块之和")
    void budgetPartsAddUpWhenNoLimit() {
        List<Spot> spots = new ArrayList<>();
        spots.add(spot(1, "宽窄巷子", 30.6690, 104.0550, 90, "0", "人文历史"));
        spots.add(spot(2, "武侯祠", 30.6450, 104.0470, 90, "50", "人文历史"));
        spots.add(spot(3, "熊猫基地", 30.7330, 104.1470, 180, "55", "自然风光"));

        ItineraryGenerator.Generated one = generator.generate(req(2, 1, null, ""), spots, foods(), hotels());
        ItineraryGenerator.Generated two = generator.generate(req(2, 2, null, ""), spots, foods(), hotels());

        Plan p = one.getPlan();
        BigDecimal sum = p.getBudgetTicket().add(p.getBudgetFood())
                .add(p.getBudgetHotel()).add(p.getBudgetTransport());
        assertEquals(0, sum.compareTo(p.getBudgetTotal()), "四块预算加总应等于总预算");

        assertTrue(two.getPlan().getBudgetTicket().compareTo(p.getBudgetTicket()) > 0,
                "两个人门票应该比一个人贵");
    }

    @Test
    @DisplayName("钱不够时如实写超支，不偷偷把预算改小")
    void overBudgetIsReported() {
        List<Spot> spots = new ArrayList<>();
        spots.add(spot(1, "宽窄巷子", 30.6690, 104.0550, 90, "0", "人文历史"));
        spots.add(spot(2, "武侯祠", 30.6450, 104.0470, 90, "150", "人文历史"));
        spots.add(spot(3, "熊猫基地", 30.7330, 104.1470, 180, "200", "自然风光"));

        ItineraryGenerator.Generated g = generator.generate(req(3, 2, "100", ""), spots, foods(), hotels());

        Plan p = g.getPlan();
        assertNotNull(p.getReason());
        assertTrue(p.getReason().contains("超出"),
                "超预算时说明里应写明超出，实际是：" + p.getReason());
        BigDecimal actual = p.getBudgetTicket().add(p.getBudgetFood())
                .add(p.getBudgetHotel()).add(p.getBudgetTransport());
        assertTrue(actual.compareTo(new BigDecimal("100")) > 0,
                "实际花费应如实算出来，不能因为超预算就压回去");
        assertEquals(0, p.getBudgetTotal().compareTo(new BigDecimal("100")),
                "用户填的上限要原样保留，方便前端标红对比");
    }

    @Test
    @DisplayName("城市没有景点时直接报错，不返回一个空行程")
    void emptySpotsThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> generator.generate(req(2, 2, "3000", ""), new ArrayList<>(), foods(), hotels()));
    }

    @Test
    @DisplayName("偏好标签会影响景点挑选顺序")
    void preferenceTagsAffectPick() {
        List<Spot> spots = new ArrayList<>();
        spots.add(spot(1, "博物馆", 30.6690, 104.0550, 90, "0", "人文历史"));
        spots.add(spot(2, "湖边", 30.6450, 104.0470, 90, "0", "自然风光"));
        spots.add(spot(3, "古镇", 30.6600, 104.0280, 90, "0", "人文历史"));
        spots.add(spot(4, "公园", 30.6570, 104.0570, 90, "0", "自然风光"));

        // 只玩一天、标准节奏排 3 个景点，偏好「自然风光」时应优先挑自然风光
        ItineraryGenerator.Generated g = generator.generate(req(1, 2, "3000", "自然风光"), spots, foods(), hotels());
        List<String> names = new ArrayList<>();
        for (PlanItem it : g.getItems()) {
            if (it.getSpotId() != null) {
                names.add(it.getSpotName());
            }
        }
        assertEquals(3, names.size(), "标准节奏一天排 3 个景点");
        assertTrue(names.contains("湖边") || names.contains("公园"),
                "命中偏好的景点应优先入选，实际选的是：" + names);
    }
}
