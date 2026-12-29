package com.hundun.server.license;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.admin.AdminLogWriter;
import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SoftwareActivationService {

    private final SoftwareActivationCodeMapper codes;
    private final ActivationSigner signer;
    private final AdminLogWriter audit;

    SoftwareActivationService(SoftwareActivationCodeMapper codes, ActivationSigner signer, AdminLogWriter audit) {
        this.codes = codes;
        this.signer = signer;
        this.audit = audit;
    }

    public record CodeView(long id, String code, boolean enabled, Instant createdAt, Instant boundAt) {
        static CodeView from(SoftwareActivationCode row) {
            return new CodeView(row.getId(), row.getCode(), row.isEnabled(), Instant.ofEpochSecond(row.getCreatedAt()),
                    row.getBoundAt() == null ? null : Instant.ofEpochSecond(row.getBoundAt()));
        }
    }

    public PageResult<CodeView> list(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.max(1, Math.min(size, 100));
        long offset = ((long) safePage - 1) * safeSize;
        long total = codes.selectCount(null);
        List<CodeView> items = offset >= total ? List.of() : codes.selectList(
                new LambdaQueryWrapper<SoftwareActivationCode>()
                        .orderByDesc(SoftwareActivationCode::getId)
                        .last("LIMIT " + safeSize + " OFFSET " + offset))
                .stream().map(CodeView::from).toList();
        return new PageResult<>(items, total, safePage, safeSize);
    }

    @Transactional
    public CodeView create(CurrentUser.Context actor, String ip) {
        var row = new SoftwareActivationCode();
        row.setEnabled(true);
        row.setCreatedAt(Instant.now().getEpochSecond());
        for (int attempt = 0; attempt < 3; attempt++) {
            row.setCode(ActivationCodes.generate());
            try {
                codes.insert(row);
            } catch (DuplicateKeyException ex) {
                continue;
            }
            audit.write(actor, "software_activation_create", row.getId().toString(), null, ip);
            return CodeView.from(row);
        }
        throw new BusinessException(ErrorCode.INTERNAL_ERROR, "生成激活码失败，请稍后重试");
    }

    @Transactional
    public CodeView setEnabled(long id, boolean enabled, CurrentUser.Context actor, String ip) {
        SoftwareActivationCode row = codes.lockById(id);
        if (row == null) throw new BusinessException(ErrorCode.NOT_FOUND, "激活码不存在");
        if (row.isEnabled() != enabled) {
            codes.setEnabled(id, enabled);
            audit.write(actor, enabled ? "software_activation_enable" : "software_activation_disable",
                    Long.toString(id), null, ip);
            row.setEnabled(enabled);
        }
        return CodeView.from(row);
    }

    record Certificate(String license, Instant boundAt) {
    }

    enum Rejection {
        INVALID_CODE, CODE_REVOKED, DEVICE_MISMATCH
    }

    static class ActivationRejected extends RuntimeException {
        final Rejection reason;

        ActivationRejected(Rejection reason) {
            this.reason = reason;
        }
    }

    @Transactional
    public Certificate activate(String code, String device) {
        SoftwareActivationCode row = codes.lockByCode(code);
        if (row == null) throw new ActivationRejected(Rejection.INVALID_CODE);
        if (!row.isEnabled()) throw new ActivationRejected(Rejection.CODE_REVOKED);
        if (row.getDevice() != null && !row.getDevice().equals(device)) {
            throw new ActivationRejected(Rejection.DEVICE_MISMATCH);
        }
        long now = Instant.now().getEpochSecond();
        String license = signer.issue(row.getId(), device, now);
        Long boundAt = row.getBoundAt();
        if (boundAt == null) {
            if (codes.bind(row.getId(), device, now) != 1) {
                throw new IllegalStateException("Activation binding failed");
            }
            boundAt = now;
        }
        return new Certificate(license, Instant.ofEpochSecond(boundAt));
    }
}
