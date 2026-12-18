package com.hundun.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.admin.AdminLogWriter;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ServiceHelpService {

    private static final long MAX_FILE_BYTES = 2 * 1024 * 1024;

    private final ServiceMapper serviceMapper;
    private final ServiceHelpMapper helpMapper;
    private final ServiceCatalogService catalogService;
    private final AdminLogWriter logWriter;

    public ServiceHelpService(ServiceMapper serviceMapper, ServiceHelpMapper helpMapper,
                              ServiceCatalogService catalogService, AdminLogWriter logWriter) {
        this.serviceMapper = serviceMapper;
        this.helpMapper = helpMapper;
        this.catalogService = catalogService;
        this.logWriter = logWriter;
    }

    public Document read(String code, CurrentUser.Context user) {
        Service service = catalogService.requireVisibleService(code, user);
        ServiceHelp help = helpMapper.selectOne(new LambdaQueryWrapper<ServiceHelp>()
                .select(ServiceHelp::getHtml)
                .eq(ServiceHelp::getServiceId, service.getId())
                .eq(ServiceHelp::isEnabled, true));
        if (help == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "此服务暂无可阅读的帮助文档。");
        }
        return new Document(service.getName(), help.getHtml());
    }

    public List<Settings> settings() {
        var configured = helpMapper.selectList(null).stream()
                .collect(Collectors.toMap(ServiceHelp::getServiceId, Function.identity()));
        return serviceMapper.selectList(
                        new LambdaQueryWrapper<Service>().orderByAsc(Service::getSortOrder, Service::getId))
                .stream()
                .map(service -> Settings.of(service, configured.get(service.getId())))
                .toList();
    }

    @Transactional
    public Settings save(long id, boolean enabled, MultipartFile file, CurrentUser.Context actor, String ip) {
        Upload upload = file == null ? null : readUpload(file);
        Service service = serviceMapper.selectOne(new LambdaQueryWrapper<Service>()
                .eq(Service::getId, id).last("FOR UPDATE"));
        if (service == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "服务不存在。");
        }

        ServiceHelp help = helpMapper.selectById(id);
        boolean newHelp = help == null;
        if (newHelp && upload == null) {
            if (enabled) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请先上传 HTML 文件，再开启问号入口。");
            }
            return Settings.of(service, null);
        }

        if (newHelp) {
            help = new ServiceHelp();
            help.setServiceId(id);
        }
        if (upload != null) {
            help.setFileName(upload.fileName());
            help.setHtml(upload.html());
        }
        help.setEnabled(enabled);
        if (newHelp) {
            helpMapper.insert(help);
        } else {
            helpMapper.updateById(help);
        }
        String state = enabled ? "显示问号入口" : "隐藏问号入口";
        logWriter.write(actor, "SERVICE_HELP_UPDATE", service.getCode(),
                upload == null ? state : "上传 HTML，" + state, ip);
        return Settings.of(service, help);
    }

    private static Upload readUpload(MultipartFile file) {
        String originalName = file.getOriginalFilename();
        String path = originalName == null ? "" : originalName.replace('\\', '/');
        String fileName = path.substring(path.lastIndexOf('/') + 1).strip();
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".html") && !lowerName.endsWith(".htm")) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "请选择 .html 或 .htm 文件。");
        }
        if (fileName.length() > 255 || fileName.codePoints().anyMatch(Character::isISOControl)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "文件名过长或包含无效字符，请重命名后上传。");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE, "HTML 文件不能超过 2 MiB。");
        }

        try {
            String html = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
            if (html.startsWith("\uFEFF")) {
                html = html.substring(1);
            }
            if (html.isBlank() || html.indexOf('\0') >= 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "HTML 文件为空或含无效字符。");
            }
            return new Upload(fileName, html);
        } catch (CharacterCodingException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请将 HTML 文件保存为 UTF-8 编码后上传。");
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法读取上传的文件，请重新选择后上传。");
        }
    }

    public record Document(String name, String html) {}

    public record Settings(long serviceId, String code, String name, String status, boolean enabled, String fileName) {
        static Settings of(Service service, ServiceHelp help) {
            return new Settings(service.getId(), service.getCode(), service.getName(), service.getStatus(),
                    help != null && help.isEnabled(), help == null ? null : help.getFileName());
        }
    }

    private record Upload(String fileName, String html) {}
}
