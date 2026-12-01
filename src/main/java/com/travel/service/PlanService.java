package com.travel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.common.BizException;
import com.travel.dao.CityDao;
import com.travel.dao.PlanDao;
import com.travel.dao.PlanItemDao;
import com.travel.dao.ShareDao;
import com.travel.dao.SpotDao;
import com.travel.dao.StatsDao;
import com.travel.model.City;
import com.travel.model.FoodShop;
import com.travel.model.HotelZone;
import com.travel.model.Plan;
import com.travel.model.PlanDay;
import com.travel.model.PlanItem;
import com.travel.model.PlanVersion;
import com.travel.model.Share;
import com.travel.model.Spot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 行程管理（模块 3 生成 + 模块 4 编辑 + 模块 7 版本）。
 *
 * <p>权限规则集中在这里，其它地方不要重复判断：</p>
 * <ul>
 *   <li>本人 = 完全权限；</li>
 *   <li>协作成员（t_plan_member）= 可编辑；</li>
 *   <li>只读分享链接 = 只能看，任何写操作都会被 {@link #requireEditable} 拦下。</li>
 * </ul>
 */
@Service
public class PlanService {

    private final PlanDao planDao;
    private final PlanItemDao planItemDao;
    private final SpotDao spotDao;
    private final CityDao cityDao;
    private final ShareDao shareDao;
    private final StatsDao statsDao;
    private final ItineraryGenerator generator;
    private final ObjectMapper objectMapper;

    public PlanService(PlanDao planDao, PlanItemDao planItemDao, SpotDao spotDao, CityDao cityDao,
                       ShareDao shareDao, StatsDao statsDao, ItineraryGenerator generator,
                       ObjectMapper objectMapper) {
        this.planDao = planDao;
        this.planItemDao = planItemDao;
        this.spotDao = spotDao;
        this.cityDao = cityDao;
        this.shareDao = shareDao;
        this.statsDao = statsDao;
        this.generator = generator;
        this.objectMapper = objectMapper;
    }

    // ---------------- 生成 ----------------

    @Transactional
    public Plan generate(Long userId, ItineraryGenerator.GenerateRequest req) {
        if (req.getCityId() == null) {
            throw new BizException("请选择目的地城市");
        }
        City city = cityDao.findById(req.getCityId());
        if (city == null) {
            throw new BizException("城市不存在");
        }
        if (req.getDays() == null || req.getDays() < 1 || req.getDays() > 15) {
            throw new BizException("出行天数请填 1 到 15 天");
        }
        if (req.getPeople() == null || req.getPeople() < 1 || req.getPeople() > 20) {
            throw new BizException("人数请填 1 到 20 人");
        }
        if (req.getBudgetTotal() != null && req.getBudgetTotal().signum() < 0) {
            throw new BizException("总预算不能是负数，不确定就先空着");
        }
        if (req.getStartDate() == null) {
            throw new BizException("请选择出发日期");
        }

        long begin = System.currentTimeMillis();
        List<Spot> spots = spotDao.listOnline(req.getCityId(), null, null);

        ItineraryGenerator.Generated g = generator.generate(req,
                spots,
                spotDao.listFoods(req.getCityId()),
                cityDao.listHotels(req.getCityId()));

        Plan plan = g.getPlan();
        plan.setUserId(userId);
        plan.setCityName(city.getName());
        plan.setTitle(city.getName() + " " + req.getDays() + " 日行程");
        plan.setGenerateMillis(System.currentTimeMillis() - begin);
        Long planId = planDao.insert(plan);
        plan.setId(planId);

        for (PlanDay d : g.getDays()) {
            d.setPlanId(planId);
            planDao.insertDay(d);
        }
        for (PlanItem item : g.getItems()) {
            item.setPlanId(planId);
            planItemDao.insert(item);
        }
        saveSnapshot(planId, userId, "生成初始版本");
        return plan;
    }

    /**
     * 一次算三个候选方案给用户挑（模块 3「一次生成多个候选方案并按偏好匹配度对比查看」）。
     *
     * <p>三个候选用的是同一份景点数据，只是排序策略不同：按偏好、按顺路、按省钱。
     * 这里只算不存库——用户点了「用这个」再调 generate 落库，避免数据库里堆一堆没人要的方案。</p>
     */
    public List<Map<String, Object>> candidates(ItineraryGenerator.GenerateRequest req) {
        if (req.getCityId() == null) {
            throw new BizException("请选择目的地城市");
        }
        City city = cityDao.findById(req.getCityId());
        if (city == null) {
            throw new BizException("城市不存在");
        }
        if (req.getDays() == null || req.getDays() < 1 || req.getDays() > 15) {
            throw new BizException("出行天数请填 1 到 15 天");
        }
        if (req.getPeople() == null || req.getPeople() < 1 || req.getPeople() > 20) {
            throw new BizException("人数请填 1 到 20 人");
        }
        if (req.getBudgetTotal() != null && req.getBudgetTotal().signum() < 0) {
            throw new BizException("总预算不能是负数，不确定就先空着");
        }
        if (req.getStartDate() == null) {
            throw new BizException("请选择出发日期");
        }

        List<Spot> spots = spotDao.listOnline(req.getCityId(), null, null);
        List<FoodShop> foods = spotDao.listFoods(req.getCityId());
        List<HotelZone> hotels = cityDao.listHotels(req.getCityId());

        String[][] strategies = {
                {"PREFERENCE", "按偏好推荐"},
                {"DISTANCE", "少跑路"},
                {"BUDGET", "省门票"}
        };
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] st : strategies) {
            ItineraryGenerator.GenerateRequest copy = copyOf(req);
            copy.setStrategy(st[0]);
            ItineraryGenerator.Generated g = generator.generate(copy, spots, foods, hotels);
            Plan p = g.getPlan();

            // 挑出来的景点（不含吃饭的节点）
            List<Spot> picked = new ArrayList<>();
            for (PlanItem item : g.getItems()) {
                if (item.getSpotId() != null) {
                    for (Spot s : spots) {
                        if (s.getId().equals(item.getSpotId())) {
                            picked.add(s);
                            break;
                        }
                    }
                }
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("strategy", st[0]);
            row.put("strategyName", st[1]);
            // 方案里每个景点按天排好，前端直接照顺序显示
            List<Map<String, Object>> dayPlans = new ArrayList<>();
            for (PlanDay d : g.getDays()) {
                List<String> names = new ArrayList<>();
                for (PlanItem item : g.getItems()) {
                    if (d.getDayIndex().equals(item.getDayIndex()) && item.getSpotId() != null) {
                        names.add(item.getSpotName() == null ? "景点" : item.getSpotName());
                    }
                }
                Map<String, Object> day = new LinkedHashMap<>();
                day.put("dayIndex", d.getDayIndex());
                day.put("planDate", d.getPlanDate());
                day.put("spots", names);
                dayPlans.add(day);
            }
            row.put("days", dayPlans);
            row.put("spotCount", picked.size());
            row.put("matchRate", ItineraryGenerator.matchRate(picked, req.getTags()));
            row.put("budgetTicket", p.getBudgetTicket());
            row.put("budgetFood", p.getBudgetFood());
            row.put("budgetHotel", p.getBudgetHotel());
            row.put("budgetTransport", p.getBudgetTransport());
            BigDecimal sum = zero(p.getBudgetTicket()).add(zero(p.getBudgetFood()))
                    .add(zero(p.getBudgetHotel())).add(zero(p.getBudgetTransport()));
            row.put("estimated", sum);
            row.put("reason", p.getReason());
            out.add(row);
        }
        return out;
    }

    private static BigDecimal zero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** 复制一份请求参数，免得改 strategy 时污染原来的对象 */
    private static ItineraryGenerator.GenerateRequest copyOf(ItineraryGenerator.GenerateRequest src) {
        ItineraryGenerator.GenerateRequest c = new ItineraryGenerator.GenerateRequest();
        c.setCityId(src.getCityId());
        c.setStartDate(src.getStartDate());
        c.setDays(src.getDays());
        c.setPeople(src.getPeople());
        c.setBudgetTotal(src.getBudgetTotal());
        c.setTags(src.getTags());
        c.setPace(src.getPace());
        return c;
    }

    // ---------------- 查询与权限 ----------------

    public Plan get(Long planId) {
        Plan p = planDao.findById(planId);
        if (p == null) {
            throw new BizException("行程不存在或已删除");
        }
        return p;
    }

    /** 只有本人和协作成员能读（分享链接走另外的只读接口） */
    public Plan requireReadable(Long planId, Long userId) {
        Plan p = get(planId);
        if (p.getUserId().equals(userId)) {
            return p;
        }
        if (shareDao.findMember(planId, userId) != null) {
            return p;
        }
        throw new BizException("你没有权限查看这个行程");
    }

    /** 任何写操作都必须过这里：本人 或 协作成员 */
    public Plan requireEditable(Long planId, Long userId) {
        Plan p = get(planId);
        if (p.getUserId().equals(userId)) {
            return p;
        }
        if (shareDao.findMember(planId, userId) != null) {
            return p;
        }
        throw new BizException("只读权限不能修改这个行程");
    }

    /** 通过分享 token 读行程，只允许读 */
    public Plan readByToken(String token) {
        Share s = shareDao.findByToken(token);
        if (s == null) {
            throw new BizException("分享链接不存在或已失效");
        }
        if (s.getExpireAt() != null && s.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BizException("分享链接已过期");
        }
        return get(s.getPlanId());
    }

    public List<Plan> listMine(Long userId) {
        return planDao.listByUser(userId);
    }

    public Map<String, Object> detail(Long planId) {
        Plan p = get(planId);
        List<PlanDay> days = planDao.listDays(planId);
        List<PlanItem> items = planItemDao.listByPlan(planId);
        // 按天分桶，前端直接渲染
        Map<Integer, List<PlanItem>> byDay = new LinkedHashMap<>();
        for (PlanItem it : items) {
            byDay.computeIfAbsent(it.getDayIndex(), k -> new ArrayList<>()).add(it);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("plan", p);
        out.put("days", days);
        out.put("itemsByDay", byDay);
        out.put("conflicts", checkConflicts(planId));
        return out;
    }

    // ---------------- 编辑 ----------------

    @Transactional
    public void updateBasic(Long planId, Long userId, Plan form) {
        Plan p = requireEditable(planId, userId);
        if (form.getTitle() != null && !form.getTitle().isBlank()) {
            p.setTitle(form.getTitle().trim());
        }
        if (form.getBudgetTotal() != null) {
            p.setBudgetTotal(form.getBudgetTotal());
        }
        if (form.getPeople() != null && form.getPeople() > 0) {
            p.setPeople(form.getPeople());
        }
        p.setUpdatedAt(LocalDateTime.now());
        planDao.updateBasic(p);
    }

    /** 拖拽调整顺序：seq 表示「插到这一天的第几个」，不是直接覆盖 */
    @Transactional
    public void moveItem(Long itemId, Long userId, int dayIndex, int seq) {
        PlanItem item = planItemDao.findById(itemId);
        if (item == null) {
            throw new BizException("行程条目不存在");
        }
        requireEditable(item.getPlanId(), userId);
        if (item.getLocked() != null && item.getLocked() == 1) {
            throw new BizException("这个节点被锁定了，先解锁再拖动");
        }
        if (dayIndex < 1) {
            throw new BizException("天数不合法");
        }
        int oldDay = item.getDayIndex() == null ? dayIndex : item.getDayIndex();

        // 目标天里除自己以外的条目，保持原来的先后顺序
        List<PlanItem> sameDay = new ArrayList<>();
        for (PlanItem it : planItemDao.listByPlan(item.getPlanId())) {
            if (it.getDayIndex() != null && it.getDayIndex() == dayIndex && !it.getId().equals(itemId)) {
                sameDay.add(it);
            }
        }
        // 插到第几个：前端传的是「插到哪个条目之前」的那个条目的编号
        // 找到了就插到它前面；没找到（比如拖到当天最后）就放到末尾
        int pos = sameDay.size();
        for (int i = 0; i < sameDay.size(); i++) {
            PlanItem it = sameDay.get(i);
            if (it.getSeq() != null && it.getSeq() == seq) {
                pos = i;
                break;
            }
        }
        sameDay.add(pos, item);
        // 这里必须无条件写回：跨天拖的时候，被拖的条目 seq 可能刚好等于新位置，
        // 按「seq 没变就跳过」的写法会漏掉 day_index，结果这天多出一条、那天少一条。
        for (int i = 0; i < sameDay.size(); i++) {
            planItemDao.updatePosition(sameDay.get(i).getId(), dayIndex, i + 1);
        }
        // 跨天拖动时，原来那一天也要重新编号
        if (oldDay != dayIndex) {
            normalizeDay(item.getPlanId(), oldDay);
        }
        planDao.touch(item.getPlanId());
    }

    /** 把某一天的条目按现有顺序重新编号，保证序号从 1 连到 n */
    private void normalizeDay(Long planId, int dayIndex) {
        List<PlanItem> all = planItemDao.listByPlan(planId);
        int n = 1;
        for (PlanItem it : all) {
            if (it.getDayIndex() != null && it.getDayIndex() == dayIndex) {
                if (it.getSeq() == null || it.getSeq() != n) {
                    planItemDao.updatePosition(it.getId(), dayIndex, n);
                }
                n++;
            }
        }
    }

    /** 锁定/解锁关键节点：锁定后重新生成不会动它 */
    @Transactional
    public void setLocked(Long itemId, Long userId, boolean locked) {
        PlanItem item = planItemDao.findById(itemId);
        if (item == null) {
            throw new BizException("行程条目不存在");
        }
        requireEditable(item.getPlanId(), userId);
        item.setLocked(locked ? 1 : 0);
        planItemDao.update(item);
    }

    @Transactional
    public void deleteItem(Long itemId, Long userId) {
        PlanItem item = planItemDao.findById(itemId);
        if (item == null) {
            throw new BizException("行程条目不存在");
        }
        requireEditable(item.getPlanId(), userId);
        if (item.getLocked() != null && item.getLocked() == 1) {
            throw new BizException("锁定的节点不能删除，请先解锁");
        }
        planItemDao.delete(itemId);
        planDao.touch(item.getPlanId());
    }

    /** 追加一个景点到某天的末尾 */
    @Transactional
    public void addSpot(Long planId, Long userId, Long spotId, int dayIndex) {
        requireEditable(planId, userId);
        Spot s = spotDao.findById(spotId);
        if (s == null) {
            throw new BizException("景点不存在");
        }
        int seq = planItemDao.countByDay(planId, dayIndex) + 1;
        PlanItem item = new PlanItem();
        item.setPlanId(planId);
        item.setDayIndex(dayIndex);
        item.setSeq(seq);
        item.setSpotId(s.getId());
        item.setSpotName(s.getName());
        item.setStartTime("09:00");
        item.setEndTime("10:30");
        item.setDurationMinutes(s.getSuggestMinutes() == null ? 90 : s.getSuggestMinutes());
        item.setTransportMode("步行");
        item.setTransportMinutes(0);
        item.setLocked(0);
        item.setLat(s.getLat());
        item.setLng(s.getLng());
        item.setTags(s.getTags());
        planItemDao.insert(item);
        planDao.touch(planId);
    }

    /** 替换同类景点：同一个城市里换个别的，天数和顺序不变 */
    @Transactional
    public void replaceItem(Long itemId, Long userId, Long newSpotId) {
        PlanItem item = planItemDao.findById(itemId);
        if (item == null) {
            throw new BizException("行程条目不存在");
        }
        requireEditable(item.getPlanId(), userId);
        Spot s = spotDao.findById(newSpotId);
        if (s == null) {
            throw new BizException("新景点不存在");
        }
        item.setSpotId(s.getId());
        item.setSpotName(s.getName());
        item.setDurationMinutes(s.getSuggestMinutes() == null ? 90 : s.getSuggestMinutes());
        item.setLat(s.getLat());
        item.setLng(s.getLng());
        item.setTags(s.getTags());
        planItemDao.update(item);
        planDao.touch(item.getPlanId());
    }

    // ---------------- 校验 + 预算 ----------------

    /**
     * 时间冲突校验（模块 4 要求「实时校验」）：
     * 同一天内两条记录时间重叠、或者通勤时间明显不够、或者单日超过 12 小时。
     */
    public List<Map<String, String>> checkConflicts(Long planId) {
        List<PlanItem> items = planItemDao.listByPlan(planId);
        List<Map<String, String>> conflicts = new ArrayList<>();
        Map<Integer, List<PlanItem>> byDay = new LinkedHashMap<>();
        for (PlanItem it : items) {
            byDay.computeIfAbsent(it.getDayIndex(), k -> new ArrayList<>()).add(it);
        }
        for (Map.Entry<Integer, List<PlanItem>> e : byDay.entrySet()) {
            List<PlanItem> list = e.getValue();
            list.sort((a, b) -> toMinutes(a.getStartTime()) - toMinutes(b.getStartTime()));
            for (int i = 1; i < list.size(); i++) {
                PlanItem prev = list.get(i - 1);
                PlanItem cur = list.get(i);
                int prevEnd = toMinutes(prev.getEndTime());
                int curStart = toMinutes(cur.getStartTime());
                if (curStart < prevEnd) {
                    conflicts.add(conflict(e.getKey(), prev.getSpotName(), cur.getSpotName(),
                            "时间重叠：上一条 " + prev.getEndTime() + " 结束，这一条 " + cur.getStartTime() + " 开始"));
                } else if (curStart - prevEnd < (cur.getTransportMinutes() == null ? 0 : cur.getTransportMinutes())) {
                    conflicts.add(conflict(e.getKey(), prev.getSpotName(), cur.getSpotName(),
                            "通勤时间不足：路上要 " + cur.getTransportMinutes() + " 分钟，实际只留了 " + (curStart - prevEnd) + " 分钟"));
                }
            }
            if (!list.isEmpty()) {
                int total = toMinutes(list.get(list.size() - 1).getEndTime()) - toMinutes(list.get(0).getStartTime());
                if (total > 12 * 60) {
                    conflicts.add(conflict(e.getKey(), null, null, "这一天排了 " + (total / 60) + " 小时，太满了"));
                }
            }
        }
        return conflicts;
    }

    private Map<String, String> conflict(int day, String a, String b, String msg) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("day", "第 " + day + " 天");
        m.put("from", a == null ? "" : a);
        m.put("to", b == null ? "" : b);
        m.put("message", msg);
        return m;
    }

    /** 重新计算预算：门票、餐饮、住宿、交通四块 */
    @Transactional
    public Plan recalcBudget(Long planId, Long userId) {
        Plan p = requireEditable(planId, userId);
        List<PlanItem> items = planItemDao.listByPlan(planId);
        BigDecimal ticket = BigDecimal.ZERO;
        BigDecimal food = BigDecimal.ZERO;
        for (PlanItem it : items) {
            if (it.getSpotId() == null) {
                // 餐饮条目：按人均 60 估
                food = food.add(new BigDecimal("60").multiply(BigDecimal.valueOf(p.getPeople())));
            } else {
                Spot s = spotDao.findById(it.getSpotId());
                if (s != null && s.getTicketPrice() != null) {
                    ticket = ticket.add(s.getTicketPrice().multiply(BigDecimal.valueOf(p.getPeople())));
                }
            }
        }
        int nights = Math.max(0, p.getDays() - 1);
        BigDecimal hotel = new BigDecimal("300").multiply(BigDecimal.valueOf((long) nights * Math.max(1, p.getPeople() / 2)));
        BigDecimal transport = new BigDecimal("30").multiply(BigDecimal.valueOf(p.getPeople())).multiply(BigDecimal.valueOf(p.getDays()));
        p.setBudgetTicket(ticket);
        p.setBudgetFood(food);
        p.setBudgetHotel(hotel);
        p.setBudgetTransport(transport);
        p.setBudgetTotal(ticket.add(food).add(hotel).add(transport));
        p.setUpdatedAt(LocalDateTime.now());
        planDao.updateBasic(p);
        return p;
    }

    // ---------------- 版本 ----------------

    /** 每改一次存一份快照，可以回滚到任意历史版本 */
    public void saveSnapshot(Long planId, Long userId, String remark) {
        try {
            Map<String, Object> snap = new LinkedHashMap<>();
            snap.put("plan", planDao.findById(planId));
            snap.put("days", planDao.listDays(planId));
            snap.put("items", planItemDao.listByPlan(planId));
            PlanVersion v = new PlanVersion();
            v.setPlanId(planId);
            v.setVersionNo(shareDao.nextVersionNo(planId));
            v.setSnapshotJson(objectMapper.writeValueAsString(snap));
            v.setCreatedBy(userId);
            shareDao.insertVersion(v);
        } catch (Exception ex) {
            // 存档失败不能影响主流程，但要能看见
            System.err.println("[版本快照失败] plan=" + planId + " " + ex.getMessage());
        }
    }

    public List<PlanVersion> listVersions(Long planId) {
        return shareDao.listVersions(planId);
    }

    @Transactional
    public void restoreVersion(Long planId, Long userId, Long versionId) {
        requireEditable(planId, userId);
        PlanVersion v = shareDao.findVersion(versionId);
        if (v == null || !v.getPlanId().equals(planId)) {
            throw new BizException("版本不存在");
        }
        try {
            Map<String, Object> snap = objectMapper.readValue(v.getSnapshotJson(),
                    new TypeReference<Map<String, Object>>() { });
            List<PlanItem> items = objectMapper.convertValue(snap.get("items"), new TypeReference<List<PlanItem>>() { });
            planItemDao.deleteByPlan(planId);
            for (PlanItem it : items) {
                it.setId(null);
                it.setPlanId(planId);
                planItemDao.insert(it);
            }
            saveSnapshot(planId, userId, "回滚到版本 " + v.getVersionNo());
        } catch (Exception ex) {
            throw new BizException("版本数据损坏，无法回滚：" + ex.getMessage());
        }
    }

    @Transactional
    public void deletePlan(Long planId, Long userId) {
        Plan p = get(planId);
        if (!p.getUserId().equals(userId)) {
            throw new BizException("只有创建者可以删除行程");
        }
        // 先清挂在行程上的东西，再删行程本身。
        // 顺序反过来的话，中间某一步失败就会留下指向不存在行程的脏记录。
        planItemDao.deleteByPlan(planId);
        planDao.deleteDays(planId);
        shareDao.deleteAllOfPlan(planId);
        statsDao.deleteAllOfPlan(planId);
        planDao.delete(planId);
    }

    private static int toMinutes(String hhmm) {
        if (hhmm == null || !hhmm.contains(":")) {
            return 0;
        }
        String[] parts = hhmm.split(":");
        try {
            return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String toHhmm(int minutes) {
        int m = ((minutes % 1440) + 1440) % 1440;
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    /** 是不是吃饭那一格：景点为空、名字里带午餐/晚餐 */
    private static boolean isMeal(PlanItem it) {
        if (it.getSpotId() != null) {
            return false;
        }
        String text = (it.getSpotName() == null ? "" : it.getSpotName())
                + (it.getRemark() == null ? "" : it.getRemark());
        return text.contains("餐");
    }

    private static boolean isDinner(PlanItem it) {
        String text = (it.getSpotName() == null ? "" : it.getSpotName())
                + (it.getRemark() == null ? "" : it.getRemark());
        return text.contains("晚餐");
    }

    /**
     * 把某一天的时间轴按当前顺序重排一遍。
     *
     * <p>改完顺序、加景点、改停留时长之后都要调它，否则会出现
     * 「后一个景点的时间早于前一个」这种明显不对的情况。</p>
     *
     * <p>规则跟生成时保持一致：9:00 开始、景点按停留时长、
     * 午饭卡 12:00、晚饭卡 18:00、中间按坐标算通勤；
     * 被锁定的条目位置和时间都不动，只在它后面接着排。</p>
     */
    private void rescheduleDay(Long planId, int dayIndex) {
        List<PlanItem> all = planItemDao.listByPlan(planId);
        List<PlanItem> list = new ArrayList<>();
        for (PlanItem it : all) {
            if (it.getDayIndex() != null && it.getDayIndex() == dayIndex) {
                list.add(it);
            }
        }
        if (list.isEmpty()) {
            return;
        }
        int clock = 9 * 60;
        PlanItem prev = null;
        for (PlanItem it : list) {
            if (it.getLocked() != null && it.getLocked() == 1) {
                // 锁定的不动，但后面要从它结束的时间接着排
                int end = toMinutes(it.getEndTime());
                if (end > clock) {
                    clock = end;
                }
                prev = it;
                continue;
            }
            if (isMeal(it)) {
                boolean dinner = isDinner(it);
                int target = dinner ? 18 * 60 : 12 * 60;
                int dur = dinner ? 75 : 60;
                int start = Math.max(target, clock + 10);
                it.setStartTime(toHhmm(start));
                it.setEndTime(toHhmm(start + dur));
                it.setDurationMinutes(dur);
                it.setTransportMinutes(Math.max(5, start - clock));
                it.setTransportMode("步行");
                clock = start + dur;
                prev = it;
                continue;
            }
            int to = 0;
            if (prev != null) {
                to = ItineraryGenerator.travelMinutes(prev.getLat(), prev.getLng(), it.getLat(), it.getLng());
            }
            int dur = it.getDurationMinutes() == null ? 90 : it.getDurationMinutes();
            clock += to;
            it.setTransportMinutes(to);
            it.setTransportMode(ItineraryGenerator.travelMode(prev == null ? null : prev.getLat(),
                    prev == null ? null : prev.getLng(), it.getLat(), it.getLng()));
            it.setStartTime(toHhmm(clock));
            it.setEndTime(toHhmm(clock + dur));
            clock += dur;
            prev = it;
        }
        for (PlanItem it : list) {
            planItemDao.update(it);
        }
    }

    /** 模块 4「调整游玩时长」：改完把当天时间轴顺下去 */
    @Transactional
    public void setDuration(Long itemId, Long userId, int minutes) {
        PlanItem item = planItemDao.findById(itemId);
        if (item == null) {
            throw new BizException("行程条目不存在");
        }
        requireEditable(item.getPlanId(), userId);
        if (minutes < 15 || minutes > 480) {
            throw new BizException("停留时长要在 15 到 480 分钟之间");
        }
        item.setDurationMinutes(minutes);
        planItemDao.update(item);
        rescheduleDay(item.getPlanId(), item.getDayIndex());
        planDao.touch(item.getPlanId());
    }

    /**
     * 模块 4「锁定部分节点后重新生成」。
     *
     * <p>做法：用原来的参数把生成算法再跑一遍，然后把「已锁定」的景点
     * 塞回它原来所在的那一天（替换当天前几个位置），其余全部重排。
     * 锁定的景点本身、它的停留时长、它所在的天都不变。</p>
     */
    @Transactional
    public void regenerate(Long planId, Long userId) {
        Plan plan = requireEditable(planId, userId);
        List<PlanItem> old = planItemDao.listByPlan(planId);

        // 1. 记下锁定的景点：第几天 -> 哪几个景点（按原来的顺序）
        Map<Integer, List<PlanItem>> lockedByDay = new LinkedHashMap<>();
        for (PlanItem it : old) {
            if (it.getLocked() != null && it.getLocked() == 1 && it.getSpotId() != null) {
                lockedByDay.computeIfAbsent(it.getDayIndex(), k -> new ArrayList<>()).add(it);
            }
        }
        if (lockedByDay.isEmpty()) {
            throw new BizException("先把想保留的景点锁定，再重新生成");
        }

        // 2. 用原参数重跑生成
        ItineraryGenerator.GenerateRequest req = new ItineraryGenerator.GenerateRequest();
        req.setCityId(plan.getCityId());
        req.setStartDate(plan.getStartDate());
        req.setDays(plan.getDays());
        req.setPeople(plan.getPeople());
        req.setBudgetTotal(plan.getBudgetTotal());
        req.setTags(plan.getTags());
        req.setPace(plan.getPace());

        long begin = System.currentTimeMillis();
        ItineraryGenerator.Generated g = generator.generate(req,
                spotDao.listOnline(plan.getCityId(), null, null),
                spotDao.listFoods(plan.getCityId()),
                cityDao.listHotels(plan.getCityId()));

        // 3. 把锁定的景点塞回原来那天
        for (Map.Entry<Integer, List<PlanItem>> e : lockedByDay.entrySet()) {
            int day = e.getKey();
            List<PlanItem> locks = e.getValue();
            Set<Long> lockIds = new HashSet<>();
            for (PlanItem lock : locks) {
                lockIds.add(lock.getSpotId());
            }
            // 新布局里如果正好也排了这几个景点，先删掉，不然会重复出现两次
            Iterator<PlanItem> it = g.getItems().iterator();
            while (it.hasNext()) {
                PlanItem p = it.next();
                if (p.getDayIndex() == day && p.getSpotId() != null && lockIds.contains(p.getSpotId())) {
                    it.remove();
                }
            }
            // 再把锁定的景点按原顺序放回当天前几个位置
            int k = 0;
            for (PlanItem item : g.getItems()) {
                if (item.getDayIndex() != day || item.getSpotId() == null) {
                    continue;
                }
                if (k >= locks.size()) {
                    break;
                }
                PlanItem lock = locks.get(k++);
                item.setSpotId(lock.getSpotId());
                item.setSpotName(lock.getSpotName());
                item.setLat(lock.getLat());
                item.setLng(lock.getLng());
                item.setTags(lock.getTags());
                if (lock.getDurationMinutes() != null) {
                    item.setDurationMinutes(lock.getDurationMinutes());
                }
                item.setLocked(1);
            }
        }

        // 4. 整份替换，餐饮和时间由生成算法重新排
        planItemDao.deleteByPlan(planId);
        for (PlanItem item : g.getItems()) {
            item.setPlanId(planId);
            planItemDao.insert(item);
        }
        // 替换过景点之后位置变了，时间轴再顺一遍
        for (PlanDay d : g.getDays()) {
            rescheduleDay(planId, d.getDayIndex());
        }
        plan.setGenerateMillis(System.currentTimeMillis() - begin);
        plan.setSource("RULE");
        planDao.touch(planId);
        saveSnapshot(planId, userId, "锁定节点后重新生成");
    }

    /** 偏好打分：标签命中 +10，跟生成时一个口径 */
    private static double score(Spot s, String tags) {
        double v = 0;
        String st = s.getTags() == null ? "" : s.getTags();
        for (String t : tags.split(",")) {
            String x = t.trim();
            if (!x.isEmpty() && st.contains(x)) {
                v += 10;
            }
        }
        return v;
    }
}
