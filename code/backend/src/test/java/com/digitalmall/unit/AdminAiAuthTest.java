package com.digitalmall.unit;

import com.digitalmall.common.BusinessException;
import com.digitalmall.controller.AdminAiBaseController;
import com.digitalmall.controller.AdminAiController;
import com.digitalmall.entity.SysUser;
import com.digitalmall.mapper.SysUserMapper;
import com.digitalmall.security.JwtInterceptor;
import com.digitalmall.security.JwtUtil;
import com.digitalmall.security.RequireRole;
import com.digitalmall.security.UserContext;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.*;

/**
 * 管理端接口鉴权测试。
 *
 * <p>管理的 AI 配置能改模型 Key、改提示词，一旦鉴权失效等于把「改写 AI 行为」的开关暴露给所有登录用户。
 * 因此这里锁两层：
 * <ol>
 *   <li><b>注解层</b>：AI 管理端 controller 必须标注 {@code @RequireRole(ADMIN)}，用反射守护，防止后续重构时被删掉；</li>
 *   <li><b>拦截器层</b>：普通用户拿着有效 Token 也必须拿到 403，而不是被放行。</li>
 * </ol>
 *
 * <p>拦截器依赖 Redis 校验登录态，这里 mock 掉 Redis 与用户表，只验证判定分支；
 * 真实的「登出后旧 Token 失效」由集成测试覆盖。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminAiAuthTest {

    private static final long USER_ID = 9L;
    private static final String TOKEN = "header.payload.signature";

    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private JwtInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new JwtInterceptor(jwtUtil, sysUserMapper, redisTemplate);

        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(String.valueOf(USER_ID));
        when(jwtUtil.parseToken(TOKEN)).thenReturn(claims);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("login:token:" + USER_ID)).thenReturn(TOKEN);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("AI 管理端 controller 必须标注 @RequireRole(ADMIN)")
    void aiAdminControllersAreAdminOnly() {
        assertThat(AdminAiBaseController.class.getAnnotation(RequireRole.class))
                .as("AdminAiBaseController 缺少 @RequireRole(ADMIN)，配置接口会对所有登录用户开放")
                .isNotNull();
        assertThat(AdminAiBaseController.class.getAnnotation(RequireRole.class).value())
                .containsExactly(RequireRole.ADMIN);

        assertThat(AdminAiController.class.getAnnotation(RequireRole.class))
                .as("AdminAiController 缺少 @RequireRole(ADMIN)")
                .isNotNull();
        assertThat(AdminAiController.class.getAnnotation(RequireRole.class).value())
                .containsExactly(RequireRole.ADMIN);
    }

    @Test
    @DisplayName("普通用户访问管理员接口：有效 Token 也返回 403")
    void normalUserGetsForbidden() {
        when(sysUserMapper.selectById(USER_ID)).thenReturn(user(RequireRole.USER, 1));

        BusinessException ex = catchThrowableOfType(
                () -> interceptor.preHandle(requestWithToken(), new MockHttpServletResponse(), adminHandler()),
                BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(403);
        assertThat(ex.getMessage()).contains("无权");
    }

    @Test
    @DisplayName("管理员访问：放行并写入当前用户上下文")
    void adminPasses() {
        when(sysUserMapper.selectById(USER_ID)).thenReturn(user(RequireRole.ADMIN, 1));

        boolean pass = interceptor.preHandle(requestWithToken(), new MockHttpServletResponse(), adminHandler());

        assertThat(pass).isTrue();
        assertThat(UserContext.getUserId()).isEqualTo(USER_ID);
        assertThat(UserContext.get().role()).isEqualTo(RequireRole.ADMIN);
    }

    @Test
    @DisplayName("未带 Token：401 而不是 403")
    void missingTokenGets401() {
        MockHttpServletRequest req = new MockHttpServletRequest();

        BusinessException ex = catchThrowableOfType(
                () -> interceptor.preHandle(req, new MockHttpServletResponse(), adminHandler()),
                BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("Redis 不可用时返回 503，而不是把用户当成未登录")
    void redisDownGets503() {
        when(valueOperations.get(anyString())).thenThrow(new RuntimeException("connection refused"));

        BusinessException ex = catchThrowableOfType(
                () -> interceptor.preHandle(requestWithToken(), new MockHttpServletResponse(), adminHandler()),
                BusinessException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getCode())
                .as("Redis 故障是服务端问题，返回 503 才能和「Token 无效」区分开")
                .isEqualTo(503);
    }

    @Test
    @DisplayName("没有 @RequireRole 的接口是公开的，不拦截")
    void publicEndpointNotIntercepted() throws NoSuchMethodException {
        HandlerMethod handler = new HandlerMethod(
                new PublicApi(), PublicApi.class.getMethod("open"));

        boolean pass = interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), handler);

        assertThat(pass).isTrue();
        verify(jwtUtil, never()).parseToken(anyString());
    }

    // ==================== 辅助 ====================

    private static MockHttpServletRequest requestWithToken() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + TOKEN);
        return req;
    }

    private static SysUser user(int role, int status) {
        SysUser u = new SysUser();
        u.setId(USER_ID);
        u.setUsername("tester");
        u.setRole(role);
        u.setStatus(status);
        return u;
    }

    private static HandlerMethod adminHandler() {
        try {
            return new HandlerMethod(new AdminOnlyApi(), AdminOnlyApi.class.getMethod("adminOnly"));
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 模拟一个标注了管理员权限的接口 */
    static class AdminOnlyApi {
        @RequireRole(RequireRole.ADMIN)
        public void adminOnly() {
        }
    }

    /** 模拟一个公开接口 */
    static class PublicApi {
        public void open() {
        }
    }
}
