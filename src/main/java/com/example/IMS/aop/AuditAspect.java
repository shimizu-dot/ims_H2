package com.example.IMS.aop;

import java.util.LinkedHashMap;
import java.util.Map;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.CodeSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.example.IMS.controller.AuthController;
import com.example.IMS.entity.AuditLog;
import com.example.IMS.service.AuditLogService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Aspect
@Component
public class AuditAspect {
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public AuditAspect(AuditLogService auditLogService, ObjectMapper objectMapper) {
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        Map<String, Object> before = buildArgsMap(joinPoint);
        String beforeJson = toJson(before);
        String userId = resolveUserId();
        String ipAddress = resolveIpAddress();
        String entityId = resolveEntityId(before);

        try {
            Object result = joinPoint.proceed();
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("args", before);
            after.put("result", result);

            AuditLog success = new AuditLog();
            success.setAction(auditable.action());
            success.setEntityType(auditable.entityType());
            success.setEntityId(entityId);
            success.setUserId(userId);
            success.setOldValue(beforeJson);
            success.setNewValue(toJson(after));
            success.setIpAddress(ipAddress);
            success.setStatus("SUCCESS");
            success.setErrorMessage(null);
            try {
                auditLogService.recordAudit(success);
            } catch (Exception ignored) {
            }
            return result;
        } catch (Throwable ex) {
            AuditLog failed = new AuditLog();
            failed.setAction(auditable.action());
            failed.setEntityType(auditable.entityType());
            failed.setEntityId(entityId);
            failed.setUserId(userId);
            failed.setOldValue(beforeJson);
            failed.setNewValue(null);
            failed.setIpAddress(ipAddress);
            failed.setStatus("FAILED");
            failed.setErrorMessage(ex.getMessage());
            try {
                auditLogService.recordAudit(failed);
            } catch (Exception ignored) {
            }
            throw ex;
        }
    }

    private Map<String, Object> buildArgsMap(ProceedingJoinPoint joinPoint) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (joinPoint.getSignature() instanceof CodeSignature codeSignature) {
            String[] names = codeSignature.getParameterNames();
            Object[] args = joinPoint.getArgs();
            for (int i = 0; i < names.length; i++) {
                values.put(names[i], i < args.length ? args[i] : null);
            }
            return values;
        }
        Object[] args = joinPoint.getArgs();
        for (int i = 0; i < args.length; i++) {
            values.put("arg" + i, args[i]);
        }
        return values;
    }

    private String resolveUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getName() != null && !authentication.getName().isBlank()) {
            return authentication.getName();
        }
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpSession session = sra.getRequest().getSession(false);
            if (session != null) {
                Object sessionUser = session.getAttribute(AuthController.SESSION_USER_CODE);
                if (sessionUser != null) {
                    return String.valueOf(sessionUser);
                }
            }
        }
        return "anonymous";
    }

    private String resolveIpAddress() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (!(attrs instanceof ServletRequestAttributes sra)) {
            return "unknown";
        }
        HttpServletRequest req = sra.getRequest();
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private String resolveEntityId(Map<String, Object> args) {
        Object id = args.get("id");
        if (id == null) {
            id = args.get("userId");
        }
        if (id == null) {
            id = args.get("productId");
        }
        return id == null ? null : String.valueOf(id);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return "{\"error\":\"json_serialize_failed\"}";
        }
    }
}
