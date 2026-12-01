/* ============================================================
   公共脚本：所有页面都引这一个。
   里面有三件事：
     1. api()  —— 统一请求，自动带 CSRF 令牌、自动处理错误
     2. toast() —— 页面顶部的小提示
     3. renderNav() —— 顶部导航条（自动显示登录/未登录状态）
   ============================================================ */

let csrfToken = '';
let currentUser = null;

/* ---------- 1. 请求封装 ---------- */

// 先领一个 CSRF 令牌。页面加载时调用一次即可。
async function ensureCsrf() {
    if (csrfToken) return csrfToken;
    const r = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
    const j = await r.json();
    csrfToken = j.data.token;
    return csrfToken;
}

/**
 * 调用后端接口。
 * @param path  例如 '/api/cities'
 * @param opt   { method: 'POST', body: {...} }
 * @returns 后端返回的 data 字段；失败时抛出异常
 */
async function api(path, opt = {}) {
    const method = (opt.method || 'GET').toUpperCase();
    const headers = { 'Accept': 'application/json' };
    const cfg = { method, credentials: 'same-origin', headers };

    if (method !== 'GET' && method !== 'HEAD') {
        await ensureCsrf();
        headers['X-CSRF-Token'] = csrfToken;
    }
    if (opt.form !== undefined) {
        // 上传文件用：Content-Type 交给浏览器自己带（含 boundary），不要手动设
        cfg.body = opt.form;
    } else if (opt.body !== undefined) {
        headers['Content-Type'] = 'application/json';
        cfg.body = typeof opt.body === 'string' ? opt.body : JSON.stringify(opt.body);
    }

    let res;
    try {
        res = await fetch(path, cfg);
    } catch (e) {
        throw new AppError(5000, '连不上服务器，请确认程序还在运行');
    }

    let json;
    try {
        json = await res.json();
    } catch (e) {
        throw new AppError(5000, '服务器返回格式不对（HTTP ' + res.status + '）');
    }

    if (json.code !== 0) {
        // 登录状态失效：回登录页，并记住原来想去的页面
        if (json.code === 2000 && !path.startsWith('/api/auth/')) {
            location.href = 'login.html?from=' + encodeURIComponent(location.pathname + location.search);
            throw new AppError(json.code, json.message);
        }
        throw new AppError(json.code, json.message);
    }
    return json.data;
}

class AppError extends Error {
    constructor(code, message) {
        super(message);
        this.code = code;
    }
}

/* ---------- 2. 小提示 ---------- */

function toast(message, type = '') {
    let box = document.getElementById('toast-box');
    if (!box) {
        box = document.createElement('div');
        box.id = 'toast-box';
        document.body.appendChild(box);
    }
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.textContent = message;          // 用 textContent，防止留言内容里的脚本被当代码执行
    box.appendChild(el);
    setTimeout(() => el.remove(), 2600);
}

// 统一的错误处理：把后端的话原样显示出来，别自己编
function showError(e) {
    const msg = e && e.message ? e.message : '操作失败';
    toast(msg, 'error');
    console.error(e);
}

/* ---------- 3. 顶部导航 ---------- */

const NAV_ITEMS = [
    { href: 'index.html', text: '目的地' },
    { href: 'plan-new.html', text: '做规划' },
    { href: 'my-plans.html', text: '我的行程' },
    { href: 'stats.html', text: '数据看板' }
];

async function renderNav() {
    // 先问后端当前登录的是谁
    try {
        const me = await api('/api/auth/me');
        currentUser = me.user;
    } catch (e) {
        currentUser = null;
    }

    const nav = document.createElement('div');
    nav.className = 'navbar';

    const logo = document.createElement('a');
    logo.className = 'logo';
    logo.href = 'index.html';
    logo.textContent = '旅行方案智能规划';
    nav.appendChild(logo);

    const here = location.pathname.split('/').pop() || 'index.html';
    NAV_ITEMS.forEach(it => {
        const a = document.createElement('a');
        a.className = 'nav-item' + (here === it.href ? ' active' : '');
        a.href = it.href;
        a.textContent = it.text;
        nav.appendChild(a);
    });

    const spacer = document.createElement('div');
    spacer.className = 'spacer';
    nav.appendChild(spacer);

    if (currentUser) {
        const box = document.createElement('div');
        box.className = 'user-box';

        if (currentUser.role === 'ADMIN') {
            const admin = document.createElement('a');
            admin.className = 'nav-item';
            admin.href = 'admin.html';
            admin.textContent = '后台管理';
            box.appendChild(admin);
        }

        const name = document.createElement('a');
        name.className = 'nav-item';
        name.href = 'profile.html';
        name.textContent = currentUser.nickname || currentUser.username;
        name.title = '个人中心';
        box.appendChild(name);

        const out = document.createElement('a');
        out.href = 'javascript:void(0)';
        out.className = 'nav-item';
        out.textContent = '退出';
        out.onclick = async () => {
            try {
                await api('/api/auth/logout', { method: 'POST' });
            } catch (e) { /* 退出失败也当成功，前端清状态就行 */ }
            csrfToken = '';
            location.href = 'login.html';
        };
        box.appendChild(out);
        nav.appendChild(box);
    } else {
        const login = document.createElement('a');
        login.className = 'nav-item';
        login.href = 'login.html';
        login.textContent = '登录 / 注册';
        nav.appendChild(login);
    }

    document.body.insertBefore(nav, document.body.firstChild);
}

/* ---------- 4. 小工具 ---------- */

function money(n) {
    if (n === null || n === undefined) return '—';
    return '¥' + Number(n).toFixed(0);
}

function escapeHtml(s) {
    if (s === null || s === undefined) return '';
    return String(s)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

// 从地址栏取参数
function query(name) {
    return new URLSearchParams(location.search).get(name);
}

// 校验登录，没登录就跳走（页面级调用）
// 注意：/api/auth/me 没登录时返回的是 code=0 + user=null，不能只看请求成功
async function requireLogin() {
    let me = null;
    try {
        me = await api('/api/auth/me');
    } catch (e) {
        me = null;
    }
    currentUser = me ? me.user : null;
    if (!currentUser) {
        location.href = 'login.html?from=' + encodeURIComponent(location.pathname + location.search);
        throw new AppError(2000, '请先登录');
    }
    return currentUser;
}
