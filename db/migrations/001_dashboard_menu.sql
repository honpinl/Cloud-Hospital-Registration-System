-- 001_dashboard_menu
-- 给 ROOT 角色追加“数据看板”菜单编码；全新 init-db 已包含但保留为幂等迁移，供已有数据库安全升级。
UPDATE staff_role
SET menu_codes = CASE
        WHEN menu_codes IS NULL OR TRIM(menu_codes) = '' THEN 'admin.dashboard'
        ELSE CONCAT(menu_codes, ',admin.dashboard')
    END
WHERE role_code = 'ROOT'
  AND FIND_IN_SET('admin.dashboard', COALESCE(menu_codes, '')) = 0;
