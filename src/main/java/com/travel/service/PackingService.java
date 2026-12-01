package com.travel.service;

import com.travel.common.BizException;
import com.travel.dao.PackingDao;
import com.travel.dao.PlanDao;
import com.travel.model.PackingItem;
import com.travel.model.PackingTemplate;
import com.travel.model.Plan;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 打包清单（模块 6）。
 *
 * <p>生成规则是「条件 → 条目」的简单查表，学生一看就懂，也好改：</p>
 * <ul>
 *   <li>基础：证件、衣物、电子设备、洗漱、杂物 五类；</li>
 *   <li>天数 &gt;= 4 天加「多带换洗衣物」；</li>
 *   <li>人群含「老人」加常用药、含「亲子」加湿巾和零食、含「摄影」加备用电池；</li>
 *   <li>天气有雨加雨具（演示数据固定「多云」，可以改）。</li>
 * </ul>
 */
@Service
public class PackingService {

    private final PackingDao packingDao;
    private final PlanDao planDao;
    private final com.travel.dao.AdminDao adminDao;

    public PackingService(PackingDao packingDao, PlanDao planDao, com.travel.dao.AdminDao adminDao) {
        this.packingDao = packingDao;
        this.planDao = planDao;
        this.adminDao = adminDao;
    }

    /** 生成清单：先清空旧的再生成，避免重复 */
    public List<PackingItem> generate(Long planId, Long userId) {
        Plan plan = planDao.findById(planId);
        if (plan == null) {
            throw new BizException("行程不存在");
        }
        packingDao.deleteByPlan(planId);
        List<PackingItem> list = new ArrayList<>();
        int sort = 1;

        list.add(item(planId, userId, "证件", "身份证", sort++));
        list.add(item(planId, userId, "证件", "手机（含充电线、充电宝）", sort++));
        if (plan.getDays() != null && plan.getDays() >= 4) {
            list.add(item(planId, userId, "证件", "少量现金（备用）", sort++));
        }

        list.add(item(planId, userId, "衣物", "换洗衣物 " + Math.max(1, plan.getDays() / 2) + " 套", sort++));
        list.add(item(planId, userId, "衣物", "薄外套", sort++));
        list.add(item(planId, userId, "衣物", "舒适运动鞋", sort++));

        list.add(item(planId, userId, "电子设备", "充电器", sort++));
        list.add(item(planId, userId, "电子设备", "耳机", sort++));

        list.add(item(planId, userId, "洗漱", "牙刷牙膏", sort++));
        list.add(item(planId, userId, "洗漱", "小毛巾", sort++));
        list.add(item(planId, userId, "洗漱", "防晒霜", sort++));

        list.add(item(planId, userId, "杂物", "雨伞（演示天气为多云，备一把）", sort++));
        list.add(item(planId, userId, "杂物", "水杯", sort++));

        String crowd = plan.getTags() == null ? "" : plan.getTags();
        if (crowd.contains("老人")) {
            list.add(item(planId, userId, "药品", "常用药（降压药等本人必需）", sort++));
        }
        if (crowd.contains("亲子")) {
            list.add(item(planId, userId, "杂物", "湿巾、小零食", sort++));
            list.add(item(planId, userId, "药品", "创可贴", sort++));
        }
        if (crowd.contains("摄影")) {
            list.add(item(planId, userId, "电子设备", "备用电池 / 存储卡", sort++));
        }

        // 管理员在后台维护的额外条目（模块 10「打包清单模板维护」）
        List<String> extra = extraItems();
        for (String one : extra) {
            list.add(item(planId, userId, "杂物", one, sort++));
        }

        for (PackingItem it : list) {
            packingDao.insertItem(it);
        }
        return packingDao.listItems(planId);
    }

    /** 读后台配置 packing.extra-items，英文逗号分隔；没配就返回空 */
    private List<String> extraItems() {
        List<String> out = new ArrayList<>();
        try {
            com.travel.model.ApiConfig cfg = adminDao.findConfig("packing.extra-items");
            if (cfg == null || cfg.getConfigValue() == null) {
                return out;
            }
            for (String s : cfg.getConfigValue().split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        } catch (Exception e) {
            // 配置表没准备好也不该让生成清单失败
        }
        return out;
    }

    public List<PackingItem> list(Long planId) {
        return packingDao.listItems(planId);
    }

    public void toggle(Long itemId, Long userId, int checked) {
        PackingItem it = packingDao.findItem(itemId);
        if (it == null) {
            throw new BizException("清单条目不存在");
        }
        if (!it.getUserId().equals(userId)) {
            throw new BizException("只能改自己的清单");
        }
        packingDao.updateChecked(itemId, checked == 1 ? 1 : 0);
    }

    public void add(Long planId, Long userId, String category, String name) {
        if (name == null || name.isBlank()) {
            throw new BizException("条目名称不能为空");
        }
        PackingItem it = new PackingItem();
        it.setPlanId(planId);
        it.setUserId(userId);
        it.setCategory(category == null || category.isBlank() ? "杂物" : category);
        it.setName(name.trim());
        it.setChecked(0);
        it.setSortNo(99);
        packingDao.insertItem(it);
    }

    public void remove(Long itemId, Long userId) {
        PackingItem it = packingDao.findItem(itemId);
        if (it == null) {
            throw new BizException("清单条目不存在");
        }
        if (!it.getUserId().equals(userId)) {
            throw new BizException("只能删自己的清单");
        }
        packingDao.deleteItem(itemId);
    }

    /** 存成个人模板，下次一键套用 */
    public void saveTemplate(Long planId, Long userId, String name) {
        List<PackingItem> items = packingDao.listItems(planId);
        if (items.isEmpty()) {
            throw new BizException("清单是空的，没法存模板");
        }
        StringBuilder sb = new StringBuilder();
        for (PackingItem it : items) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(it.getCategory()).append("|").append(it.getName());
        }
        PackingTemplate t = new PackingTemplate();
        t.setUserId(userId);
        t.setName(name == null || name.isBlank() ? "我的模板" : name.trim());
        t.setItemsJson(sb.toString());
        packingDao.insertTemplate(t);
    }

    public List<PackingTemplate> templates(Long userId) {
        return packingDao.listTemplates(userId);
    }

    /** 套用模板：把模板里的条目追加到当前行程 */
    public void applyTemplate(Long planId, Long userId, Long templateId) {
        PackingTemplate t = packingDao.findTemplate(templateId);
        if (t == null || !t.getUserId().equals(userId)) {
            throw new BizException("模板不存在");
        }
        int sort = 1;
        for (String line : t.getItemsJson().split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.split("\\|", 2);
            PackingItem it = new PackingItem();
            it.setPlanId(planId);
            it.setUserId(userId);
            it.setCategory(parts.length > 0 ? parts[0] : "杂物");
            it.setName(parts.length > 1 ? parts[1] : line);
            it.setChecked(0);
            it.setSortNo(sort++);
            packingDao.insertItem(it);
        }
    }

    /** 进度：勾选数量 / 总数，页面上的进度条用 */
    public Map<String, Object> progress(Long planId) {
        List<PackingItem> items = packingDao.listItems(planId);
        int checked = 0;
        for (PackingItem it : items) {
            if (it.getChecked() != null && it.getChecked() == 1) {
                checked++;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", items.size());
        m.put("checked", checked);
        m.put("percent", items.isEmpty() ? 0 : Math.round(checked * 100.0 / items.size()));
        return m;
    }

    private PackingItem item(Long planId, Long userId, String category, String name, int sort) {
        PackingItem it = new PackingItem();
        it.setPlanId(planId);
        it.setUserId(userId);
        it.setCategory(category);
        it.setName(name);
        it.setChecked(0);
        it.setSortNo(sort);
        return it;
    }
}
