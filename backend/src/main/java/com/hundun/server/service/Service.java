package com.hundun.server.service;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.net.URI;
import java.util.List;

@Data
@TableName("services")
public class Service {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** A1/S1/O1/O2/F1/F2 */
    private String code;

    /** A/S/O/F */
    private String category;

    private String name;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    private String url;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String lanUrl;

    private ServiceEntryType entryType;

    private String icon;

    private String visibleIdentities;

    /** online/offline/preparing */
    private String status;

    private Integer sortOrder;

    public ServiceEntryType effectiveEntryType() {
        return entryType == null ? ServiceEntryType.infer(url) : entryType;
    }

    public boolean isAdminOnly() {
        if ("A2".equalsIgnoreCase(code) || "/admin".equals(url)) return true;
        if (url == null) return false;
        try {
            String path = URI.create(url).normalize().getPath();
            return "/admin/apps".equals(path) || path != null && path.startsWith("/admin/apps/");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public List<String> visibleIdentityList() {
        return visibleIdentities == null || visibleIdentities.isEmpty()
                ? List.of()
                : List.of(visibleIdentities.split(","));
    }
}
