package com.travel.service;

import com.travel.common.BizException;
import com.travel.common.XssUtil;
import com.travel.dao.AdminDao;
import com.travel.dao.PlanDao;
import com.travel.dao.ShareDao;
import com.travel.dao.UserDao;
import com.travel.model.Comment;
import com.travel.model.Plan;
import com.travel.model.PlanMember;
import com.travel.model.Share;
import com.travel.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 分享与协作（模块 7）。
 *
 * <p>分享链接有两种权限：</p>
 * <ul>
 *   <li>READ  只读：任何人拿到链接能看，不能改 —— 写接口会统一被 {@link PlanService#requireEditable} 拒绝；</li>
 *   <li>EDIT  可编辑：拿到链接并登录的人，点「加入协作」后成为成员，才能真正改。</li>
 * </ul>
 *
 * <p>留言内容不做 HTML 过滤式「清洗」，而是原样保存 + 前端一律用 textContent 渲染，
 * 这样既保留原始文本，又不会把 &lt;script&gt; 当代码执行。提交时额外用 {@link XssUtil#detectRisk}
 * 拦掉明显想注入的输入，方便验收演示。</p>
 */
@Service
public class ShareService {

    private final ShareDao shareDao;
    private final PlanDao planDao;
    private final PlanService planService;
    private final UserDao userDao;
    private final AdminDao adminDao;

    public ShareService(ShareDao shareDao, PlanDao planDao, PlanService planService, UserDao userDao,
                        AdminDao adminDao) {
        this.shareDao = shareDao;
        this.planDao = planDao;
        this.planService = planService;
        this.userDao = userDao;
        this.adminDao = adminDao;
    }

    /** 生成分享链接，permission 传 READ 或 EDIT */
    public Share createShare(Long planId, Long userId, String permission, int expireDays) {
        planService.requireEditable(planId, userId);
        Share s = new Share();
        s.setPlanId(planId);
        s.setToken(UUID.randomUUID().toString().replace("-", ""));
        s.setPermission("EDIT".equalsIgnoreCase(permission) ? "EDIT" : "READ");
        s.setCreatedBy(userId);
        s.setExpireAt(expireDays > 0 ? LocalDateTime.now().plusDays(expireDays) : null);
        shareDao.insertShare(s);
        // 回查一次，把数据库里默认写好的 status / created_at 一并带回去，
        // 不然前端拿到的 id 是空的，「停用」按钮点下去会 404
        return shareDao.findById(s.getId());
    }

    public List<Share> listShares(Long planId, Long userId) {
        planService.requireEditable(planId, userId);
        return shareDao.listByPlan(planId);
    }

    public void disableShare(Long shareId, Long userId) {
        Share target = shareDao.findById(shareId);
        if (target == null) {
            throw new BizException("分享记录不存在");
        }
        planService.requireEditable(target.getPlanId(), userId);
        shareDao.disableShare(shareId);
    }

    /** 通过 token 加入协作（必须是 EDIT 权限的链接） */
    @Transactional
    public Plan joinByToken(String token, Long userId) {
        Share s = shareDao.findByToken(token);
        if (s == null) {
            throw new BizException("分享链接无效或已关闭");
        }
        if (s.getExpireAt() != null && s.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BizException("分享链接已过期");
        }
        if (!"EDIT".equalsIgnoreCase(s.getPermission())) {
            throw new BizException("这是只读链接，加入后也不能修改");
        }
        Plan p = planDao.findById(s.getPlanId());
        if (p == null) {
            throw new BizException("行程不存在");
        }
        if (p.getUserId().equals(userId)) {
            return p;
        }
        if (shareDao.findMember(s.getPlanId(), userId) == null) {
            PlanMember m = new PlanMember();
            m.setPlanId(s.getPlanId());
            m.setUserId(userId);
            m.setRole("EDITOR");
            shareDao.insertMember(m);
        }
        return p;
    }

    public List<PlanMember> members(Long planId) {
        return shareDao.listMembers(planId);
    }

    /** 退出协作 */
    public void leave(Long planId, Long userId) {
        Plan p = planDao.findById(planId);
        if (p == null) {
            throw new BizException("行程不存在");
        }
        if (p.getUserId().equals(userId)) {
            throw new BizException("创建者不能退出自己的行程");
        }
        shareDao.deleteMember(planId, userId);
    }

    // ---------------- 留言 ----------------

    public List<Comment> listComments(Long planId) {
        return shareDao.listComments(planId);
    }

    public Comment addComment(Long planId, Long userId, String content) {
        if (content == null || content.isBlank()) {
            throw new BizException("留言不能为空");
        }
        if (content.length() > 500) {
            throw new BizException("留言最多 500 字");
        }
        if (XssUtil.hasScript(content)) {
            // 拦下之后留一条记录给管理员看，不然「内容审核」页永远空着，
            // 管理员也发现不了有人在试着发脚本。
            adminDao.insertAudit("COMMENT", planId, content,
                    "留言里含有疑似脚本内容，已被系统拦下，没有存进留言区");
            throw new BizException("留言里含有会被当成脚本执行的内容，请去掉尖括号和 script 标签");
        }
        User u = userDao.findById(userId);
        Comment c = new Comment();
        c.setPlanId(planId);
        c.setUserId(userId);
        c.setContent(content.trim());
        c.setNickname(u == null ? "匿名" : u.getNickname());
        shareDao.insertComment(c);
        return shareDao.findComment(c.getId());
    }

    public void deleteComment(Long commentId, Long userId) {
        Comment c = shareDao.findComment(commentId);
        if (c == null) {
            throw new BizException("留言不存在");
        }
        if (!c.getUserId().equals(userId)) {
            throw new BizException("只能删自己的留言");
        }
        shareDao.deleteComment(commentId);
    }
}
