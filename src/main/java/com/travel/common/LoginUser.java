package com.travel.common;

/**
 * 登录用户信息（只放需要的东西，不放密码）。
 * 登录成功后实例会存进 HttpSession。
 */
public class LoginUser {

    private Long id;
    private String username;
    private String nickname;
    private String role;      // USER 游客 / ADMIN 平台管理员

    public LoginUser() {
    }

    public LoginUser(Long id, String username, String nickname, String role) {
        this.id = id;
        this.username = username;
        this.nickname = nickname;
        this.role = role;
    }

    /** 是不是平台管理员 */
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
