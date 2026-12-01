package com.travel.service;

import com.travel.common.BizException;
import com.travel.dao.UserDao;
import com.travel.model.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 用户与角色权限（模块 1）。
 *
 * <p>课程设计里只有两种角色：</p>
 * <ul>
 *   <li>USER  普通游客：能用前台所有功能，能管自己的行程；</li>
 *   <li>ADMIN 平台管理员：额外能进 /admin 后台。</li>
 * </ul>
 * 第一次启动会自动建两个演示账号，见 {@link #initDemoAccounts()}。
 */
@Service
public class AuthService {

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserDao userDao, PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 注册。用户名不允许重复，密码至少 6 位。
     * 这里不做邮箱验证（课程设计不接邮件服务），只校验格式。
     */
    public User register(String username, String rawPassword, String nickname, String email, String phone) {
        if (username == null || username.trim().length() < 3) {
            throw new BizException("用户名至少 3 个字符");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        if (userDao.findByUsername(username.trim()) != null) {
            throw new BizException("用户名已被注册");
        }

        User u = new User();
        u.setUsername(username.trim());
        // BCrypt 自带盐，数据库里存的是不可逆的哈希，不是明文
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setNickname(nickname == null || nickname.isBlank() ? username.trim() : nickname.trim());
        u.setEmail(email);
        u.setPhone(phone);
        u.setRole("USER");
        u.setStatus(1);
        u.setPace("标准");
        u.setCrowd("朋友");
        Long id = userDao.insert(u);
        u.setId(id);
        return u;
    }

    /**
     * 登录：先查用户，再用 BCrypt 比对密码。
     * 账号被禁用（status=0）时直接拒绝，不给任何提示细节。
     */
    public User login(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            throw new BizException("请输入用户名和密码");
        }
        User u = userDao.findByUsername(username.trim());
        // 用户不存在和密码错误返回同一句提示，避免被人拿来探测账号是否存在
        if (u == null || !passwordEncoder.matches(rawPassword, u.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        if (u.getStatus() != null && u.getStatus() == 0) {
            throw new BizException("账号已被禁用，请联系管理员");
        }
        return u;
    }

    public User getById(Long id) {
        User u = userDao.findById(id);
        if (u == null) {
            throw new BizException("用户不存在");
        }
        return u;
    }

    /** 修改资料：只允许改昵称、邮箱、手机、偏好标签、节奏、人群、忌口 */
    public void updateProfile(Long userId, User form) {
        User old = getById(userId);
        old.setNickname(form.getNickname());
        old.setEmail(form.getEmail());
        old.setPhone(form.getPhone());
        old.setPreferenceTags(form.getPreferenceTags());
        old.setPace(form.getPace());
        old.setCrowd(form.getCrowd());
        old.setDietTaboo(form.getDietTaboo());
        old.setUpdatedAt(LocalDateTime.now());
        userDao.updateProfile(old);
    }

    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User u = getById(userId);
        if (!passwordEncoder.matches(oldPassword == null ? "" : oldPassword, u.getPassword())) {
            throw new BizException("原密码不正确");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        userDao.updatePassword(userId, passwordEncoder.encode(newPassword));
    }

    /**
     * 初始化演示账号。只在数据库里一个用户都没有时执行，不会覆盖已有数据。
     * 账号说明写进 README，答辩现场直接用这两个号演示。
     */
    public void initDemoAccounts() {
        if (userDao.countAll() > 0) {
            return;
        }
        registerDemo("admin", "admin123", "平台管理员", "ADMIN");
        registerDemo("demo", "demo123", "演示游客", "USER");
    }

    private void registerDemo(String username, String password, String nickname, String role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(password));
        u.setNickname(nickname);
        u.setEmail(username + "@example.com");
        u.setPhone("13800000000");
        u.setRole(role);
        u.setStatus(1);
        u.setPace("标准");
        u.setCrowd("朋友");
        u.setPreferenceTags("自然风光,美食");
        userDao.insert(u);
    }
}
