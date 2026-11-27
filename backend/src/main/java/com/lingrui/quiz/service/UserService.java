package com.lingrui.quiz.service;

import com.lingrui.quiz.common.PageBean;
import com.lingrui.quiz.common.PasswordHasher;
import com.lingrui.quiz.entity.User;
import com.lingrui.quiz.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 用户业务层。
 *
 * 校验规则和前端 web-quiz-admin 的弹窗保持一致：
 * 用户名 2—32 位、密码 6—32 位、邮箱可为空但填了要合法。
 * 两边规则一致的意义是：前端拦一道是为了体验，后端拦一道才是真正生效的那道。
 *
 * 第七周新增（对应 9-4 ~ 9-7）：
 * 用户名查重、逻辑删除（按 id / 按 username）、分页查询、用户名模糊查询。
 */
@Service
public class UserService {

    /** 重置密码用的初始密码，验收条件书指定的就是 123456 */
    public static final String DEFAULT_PASSWORD = "123456";

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserMapper userMapper;

    public UserService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public List<User> list() {
        return userMapper.findAll();
    }

    public User get(Long id) {
        User u = userMapper.findById(id);
        if (u == null) {
            throw new IllegalArgumentException("用户不存在：id=" + id);
        }
        return u;
    }

    /** 用户名是否已存在（9-5） */
    public boolean exists(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        return userMapper.countByUsername(username.trim()) > 0;
    }

    public User register(User user) {
        String username = normalizeUsername(user.getUsername());
        String raw = user.getPasswordHash();
        checkPassword(raw);

        if (userMapper.countByUsername(username) > 0) {
            throw new IllegalArgumentException("用户名已存在：" + username);
        }

        user.setUsername(username);
        user.setEmail(normalizeEmail(user.getEmail()));
        user.setPasswordHash(PasswordHasher.hash(raw));
        // 公开注册一律是普通用户；要给管理员身份只能走管理端的新增接口
        user.setUserRole(User.ROLE_USER);
        userMapper.insert(user);
        // 回查一次，把数据库生成的 created_at 也带回去
        return userMapper.findById(user.getId());
    }

    /**
     * 修改用户。
     * 密码留空表示不改；填了才重新算摘要——前端永远拿不到原密码。
     */
    public User update(Long id, User user) {
        User old = get(id);
        String username = normalizeUsername(user.getUsername());

        User sameName = userMapper.findByUsername(username);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new IllegalArgumentException("用户名已存在：" + username);
        }

        String raw = user.getPasswordHash();
        if (raw == null || raw.isBlank()) {
            user.setPasswordHash(old.getPasswordHash());
        } else {
            checkPassword(raw);
            user.setPasswordHash(PasswordHasher.hash(raw));
        }

        user.setId(id);
        user.setUsername(username);
        user.setEmail(normalizeEmail(user.getEmail()));
        // 角色没传就保持原样：mapper 会把 user_role 写成 NULL，而这一列是 NOT NULL
        if (user.getUserRole() == null) {
            user.setUserRole(old.getUserRole() == null ? User.ROLE_USER : old.getUserRole());
        } else if (user.getUserRole() != User.ROLE_USER && user.getUserRole() != User.ROLE_ADMIN) {
            throw new IllegalArgumentException("角色只能是 0 或 1");
        }
        userMapper.update(user);
        return userMapper.findById(id);
    }

    /** 逻辑删除，按 id（9-6）。删到了返回 true，没这条/已删过返回 false。 */
    public boolean deleteById(Long id) {
        return userMapper.logicDeleteById(id) > 0;
    }

    /** 逻辑删除，按用户名（9-6） */
    public boolean deleteByUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        return userMapper.logicDeleteByUsername(username.trim()) > 0;
    }

    /** 硬删除（9-6 里留的练习）：真的把行从表里删掉 */
    public boolean hardDelete(Long id) {
        return userMapper.hardDeleteById(id) > 0;
    }

    /**
     * 分页查询（9-7）。
     * keyword 为空就是普通分页；不为空就是"分页 + 用户名模糊"——
     * 视频里这块是留作作业的，这里一并做了，前端翻到第二页关键字也不会丢。
     *
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  用户名关键词，可空
     */
    /**
     * 分页查询（9-7），并支持按用户名 / 邮箱 / 角色 / 注册日期区间筛选。
     * 每个条件都是可选的，只填一个就只按它过滤；全空就是普通分页。
     *
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数
     */
    public PageBean<User> page(int page, int pageSize, String username, String email,
                               Integer role, String dateFrom, String dateTo) {
        if (page < 1) {
            page = 1;
        }
        if (pageSize < 1) {
            pageSize = 5;
        }
        if (pageSize > 100) {
            pageSize = 100;
        }

        // 起始行 = (页码 - 1) × 每页条数；第一页从 0 开始
        int start = (page - 1) * pageSize;
        String name = blankToNull(username);
        String mail = blankToNull(email);
        String from = blankToNull(dateFrom);
        String to = blankToNull(dateTo);

        long total = userMapper.countByCondition(name, mail, role, from, to);
        List<User> rows = userMapper.pageByCondition(start, pageSize, name, mail, role, from, to);

        return PageBean.of(total, rows);
    }

    /** 只按用户名查的老写法，保留给课堂上的兼容接口用 */
    public PageBean<User> page(int page, int pageSize, String keyword) {
        return page(page, pageSize, keyword, null, null, null, null);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 用户名模糊查询，不分页（9-7 的第二种查询方式） */
    public List<User> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return userMapper.findAll();
        }
        return userMapper.findByKeyword(keyword.trim());
    }

    /** 管理端新增用户：允许指定角色（0 普通 / 1 管理员） */
    public User createByAdmin(User user, Integer role) {
        User created = register(user);
        int target = role == null ? User.ROLE_USER : role;
        if (target != User.ROLE_USER && target != User.ROLE_ADMIN) {
            throw new IllegalArgumentException("角色只能是 0 或 1");
        }
        if (target != User.ROLE_USER) {
            userMapper.update(withRole(created, target));
            return userMapper.findById(created.getId());
        }
        return created;
    }

    private User withRole(User u, int role) {
        User copy = new User();
        copy.setId(u.getId());
        copy.setUsername(u.getUsername());
        copy.setPasswordHash(u.getPasswordHash());
        copy.setEmail(u.getEmail());
        copy.setUserRole(role);
        return copy;
    }

    /**
     * 登录校验：用户名 + 明文密码。
     * 密码对不上、用户不存在、被逻辑删除，一律抛同一个错误——
     * 不要区分"用户不存在"和"密码错"，那等于帮人枚举账号。
     */
    public User login(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("用户名和密码都不能为空");
        }
        User user = userMapper.findByUsername(username.trim());
        if (user == null || !PasswordHasher.matches(rawPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("用户名或密码不正确");
        }
        return user;
    }

    /** 重置密码为初始密码 123456（只有管理员能调） */
    public void resetPassword(Long id) {
        get(id);
        userMapper.updatePassword(id, PasswordHasher.hash(DEFAULT_PASSWORD));
    }

    public int count() {
        return userMapper.countAll();
    }

    private String normalizeUsername(String username) {
        if (username == null || username.trim().length() < 2) {
            throw new IllegalArgumentException("用户名至少 2 位");
        }
        String name = username.trim();
        if (name.length() > 32) {
            throw new IllegalArgumentException("用户名最多 32 位");
        }
        return name;
    }

    private void checkPassword(String raw) {
        if (raw == null || raw.length() < 6) {
            throw new IllegalArgumentException("密码至少 6 位");
        }
        if (raw.length() > 32) {
            throw new IllegalArgumentException("密码最多 32 位");
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String value = email.trim();
        if (!EMAIL.matcher(value).matches()) {
            throw new IllegalArgumentException("邮箱格式不对");
        }
        return value;
    }
}
