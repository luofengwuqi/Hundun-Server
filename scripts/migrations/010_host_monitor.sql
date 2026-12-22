INSERT INTO services (code, category, name, description, url, entry_type, icon, status, sort_order)
VALUES ('A6', 'A', '主机监控', '查看服务器资源用量与实时速率', '/admin/host-monitor', 'INTERNAL', 'monitor', 'online', 35)
ON DUPLICATE KEY UPDATE id = services.id;
