START TRANSACTION;

INSERT IGNORE INTO service_grants (user_id, service_id, allow)
SELECT DISTINCT account_identity.user_id, service.id, 1
FROM identities account_identity
JOIN users account ON account.id = account_identity.user_id
CROSS JOIN services service
WHERE (
    (service.code = 'A3' AND service.url = '/write')
    OR (
        service.category <> 'A'
        AND (service.url IS NULL OR service.url NOT IN ('/admin', '/write', '/admin/host-monitor'))
    )
)
AND (
    account_identity.type = 'ADMIN'
    OR FIND_IN_SET(account_identity.type, service.visible_identities) > 0
    OR (COALESCE(service.visible_identities, '') = '' AND (
        (account_identity.type = 'FRIEND' AND service.category = 'F')
        OR (account_identity.type = 'ENGINEER' AND service.category = 'S')
        OR (account_identity.type = 'GUEST' AND service.category = 'O')
    ))
);

COMMIT;
