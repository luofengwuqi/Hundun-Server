-- 服务初始数据（M2）。来源：docs/IMPLEMENTATION.md 第 3.5 节。
-- 外部服务使用保留域名 .invalid，部署时由配置/数据库覆盖，真实地址不入库。
INSERT IGNORE INTO services (code, category, name, description, url, entry_type, icon, status, sort_order) VALUES
('A1', 'A', 'Hermes',      '服务器管理入口',                             'https://a1.placeholder.invalid/', 'EXTERNAL', 'cpu',      'preparing', 10),
('A2', 'A', '后台管理',    '管理本站用户、身份与服务授权',               '/admin',                          'INTERNAL', 'settings', 'online',    20),
('A3', 'A', '写点什么',    '发布一条无标题的碎碎念',                     '/write',                          'INTERNAL', 'edit',     'online',    25),
('A6', 'A', '主机监控',    '查看服务器资源用量与实时速率',               '/admin/host-monitor',             'INTERNAL', 'monitor',  'online',    35),
('S1', 'S', 'Uptime Kuma', '服务器性能检测',                             'https://s1.placeholder.invalid/', 'EXTERNAL', 'monitor',  'preparing', 30),
('O1', 'O', 'HundunLab',   '馄饨系列软件官网',                            'https://o1.placeholder.invalid/', 'EXTERNAL', 'link',     'preparing', 40),
('O2', 'O', '博客',        '个人博客',                                   'https://o2.placeholder.invalid/', 'EXTERNAL', 'link',     'preparing', 50),
('F1', 'F', '大肥鱼',      '拉进 QQ 群 / 私聊、能记住很多人的 agent',     'https://f1.placeholder.invalid/', 'EXTERNAL', 'cpu',      'preparing', 60),
('F2', 'F', '文件存档',    '一人一个独立文件夹',                         'https://f2.placeholder.invalid/', 'EXTERNAL', 'folder',   'preparing', 70);
