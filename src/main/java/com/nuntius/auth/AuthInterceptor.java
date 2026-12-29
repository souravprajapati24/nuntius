package com.nuntius.auth;


import com.nuntius.platform.AppRole;
import com.nuntius.platform.ConditionalOnAppRole;
import com.nuntius.platform.error.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@ConditionalOnAppRole(AppRole.API)
public class AuthInterceptor implements HandlerInterceptor {

    private final ApiKeyAuthenticator authenticator;

    public AuthInterceptor(ApiKeyAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequiredRole required = handlerMethod.getMethodAnnotation(RequiredRole.class);
        if (required == null) {
            required = handlerMethod.getBeanType().getAnnotation(RequiredRole.class);
        }
        if (required == null) {
            throw ApiException.forbidden();
        }
        ApiPrincipal principal = authenticator.authenticate(request.getHeader("Authorization"));
        if (principal.role() != required.value()) {
            throw ApiException.forbidden();
        }
        request.setAttribute(AuthAttributes.PRINCIPAL, principal);
        return true;
    }
}