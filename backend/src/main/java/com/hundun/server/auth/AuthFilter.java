package com.hundun.server.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.license.ActivationController;
import com.hundun.server.user.Identity;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.User;
import com.hundun.server.user.UserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 会话鉴权 Filter（手写，不用 Spring Security 的鉴权链，IMPLEMENTATION §5）。
 * Bearer 票据 → 验签 → 比对 Redis → 查库确认用户存在且未禁用 → 身份实时查库写入 ThreadLocal。
 * Redis 不可用时不得放行：一律拒绝，绝不「查不到会话就当已登录」。
 */
public class AuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthFilter.class);
    private static final Pattern APP_DOWNLOAD_PATH = Pattern.compile("^/api/app/download/[1-9][0-9]{0,9}$");

    /** 免登录路径：健康检查、注册、三种登录、发验证码，以及碎碎念公开只读 GET。 */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/health",
            "/api/capabilities",
            "/api/auth/register",
            "/api/auth/login/username",
            "/api/auth/login/phone",
            "/api/auth/login/email",
            "/api/auth/login/email-code",
            "/api/auth/email-code/send",
            "/api/about",
            "/api/admin/apps/authorize",
            FileBrowserSsoController.REDEEM,
            FileBrowserSsoController.AUTHORIZE,
            MagpieSsoController.REDEEM,
            MagpieSsoController.AUTHORIZE
    );

    private final SessionService sessionService;
    private final UserMapper userMapper;
    private final IdentityMapper identityMapper;
    private final ObjectMapper objectMapper;

    public AuthFilter(SessionService sessionService,
                      UserMapper userMapper,
                      IdentityMapper identityMapper,
                      ObjectMapper objectMapper) {
        this.sessionService = sessionService;
        this.userMapper = userMapper;
        this.identityMapper = identityMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (PUBLIC_PATHS.contains(path) || isPublicPostRead(request, path) || isPublicAppRead(request, path)
                || isPublicLicenseRequest(request.getMethod(), path)) {
            filterChain.doFilter(request, response);
            return;
        }

        CurrentUser.Context context;
        try {
            context = authenticate(request);
        } catch (BusinessException ex) {
            deny(response, ex.getErrorCode(), ex.getMessage());
            return;
        } catch (Exception ex) {
            // 含 Redis 不可用：宁可拒绝，也不放行（IMPLEMENTATION §5）
            log.warn("Session verification failed type={}", ex.getClass().getName());
            deny(response, ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.getMessage());
            return;
        }

        try {
            CurrentUser.set(context);
            filterChain.doFilter(request, response);
        } finally {
            CurrentUser.clear();
        }
    }

    static boolean isPublicLicenseRequest(String method, String path) {
        return ("POST".equals(method) && ActivationController.ACTIVATE.equals(path))
                || ("GET".equals(method) && ActivationController.HEALTH.equals(path));
    }

    /**
     * 门厅碎碎念公开只读：仅放行 GET /api/posts 与 GET /api/posts/{id}。
     * /api/admin/posts* 不在此列，仍走完整鉴权与 ADMIN 判定。
     */
    private boolean isPublicPostRead(HttpServletRequest request, String path) {
        if (!"GET".equals(request.getMethod())) return false;
        if ("/api/posts".equals(path)) return true;
        return path.startsWith("/api/posts/") && path.length() > "/api/posts/".length();
    }

    /**
     * 安卓端更新查询与 APK 下载只公开 GET：
     * 查询为精确路径；下载仅接受无前导零的正整数版本号，不放宽到整个 /api/app 前缀。
     */
    static boolean isPublicAppRead(HttpServletRequest request, String path) {
        return isPublicAppRead(request.getMethod(), path);
    }

    static boolean isPublicAppRead(String method, String path) {
        if (!"GET".equals(method)) return false;
        if ("/api/app/update".equals(path)) return true;
        if (!APP_DOWNLOAD_PATH.matcher(path).matches()) return false;
        try {
            return Integer.parseInt(path.substring("/api/app/download/".length())) > 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** 鉴权成功返回上下文；失败抛业务异常或其它异常，由调用方统一转 401。 */
    private CurrentUser.Context authenticate(HttpServletRequest request) {
        return authenticate(extractBearer(request), sessionService, userMapper, identityMapper);
    }

    static CurrentUser.Context authenticate(String token, SessionService sessionService,
                                            UserMapper userMapper, IdentityMapper identityMapper) {
        if (token == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        long userId;
        try {
            userId = sessionService.verify(token);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            // 账号已删除：顺手清掉残留会话，避免 token:{id} 成为孤儿键
            sessionService.revoke(userId, token);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            // 禁用即吊销会话，恢复启用也不得复活旧票据（IMPLEMENTATION §5.4、验收 A03）
            sessionService.revoke(userId, token);
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }

        List<String> identities = identityMapper
                .selectList(new LambdaQueryWrapper<Identity>().eq(Identity::getUserId, userId))
                .stream()
                .map(Identity::getType)
                .toList();

        return new CurrentUser.Context(user.getId(), user.getUsername(), user.getEmail(), user.getPhone(), identities);
    }

    static String extractBearer(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();
        return token.isEmpty() ? null : token;
    }

    private void deny(HttpServletResponse response, ErrorCode errorCode, String message) throws IOException {
        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(errorCode.getCode(), message)));
    }
}
