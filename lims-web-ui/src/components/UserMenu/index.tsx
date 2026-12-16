import React from 'react';
import { Dropdown, Button, Modal } from 'antd';
import { LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { useIntl } from '@umijs/max';
// Relative import: .umirc.ts imports this component via esbuild,
// which does not resolve the '@/' tsconfig alias at config-parse time.
import { designTokens } from '../../theme';

/**
 * UserMenu — top-right Dropdown shown by the Umi layout's
 * `actionsRender` callback. Displays the current user's displayName
 * and a Logout item that clears the dev-login marker and redirects
 * to /login. Extracted to a .tsx file because Umi's config parser
 * (esbuild without JSX transform) does not support inline JSX in
 * .umirc.ts.
 */
export default function UserMenu({ initialState }: { initialState?: any }) {
  const intl = useIntl();
  const user = initialState?.currentUser;

  const confirmLogout = () => {
    Modal.confirm({
      title: '确认退出登录？',
      okText: '退出',
      cancelText: '取消',
      okButtonProps: { danger: true },
      onOk: async () => {
        const { logout } = await import('../../utils/auth');
        await logout();
      },
    });
  };

  return (
    <Dropdown
      menu={{
        items: [
          {
            key: 'name',
            label: (
              <div style={{ padding: '4px 0' }}>
                <div style={{ fontWeight: 600 }}>
                  {user?.displayName || intl.formatMessage({ id: 'userMenu.unknown' })}
                </div>
                <div style={{ fontSize: 12, color: designTokens.color.textSecondary }}>
                  {user?.roles || ''}
                </div>
              </div>
            ),
            disabled: true,
          },
          { type: 'divider' as const },
          {
            key: 'logout',
            icon: <LogoutOutlined />,
            label: intl.formatMessage({ id: 'userMenu.logout' }),
            onClick: confirmLogout,
          },
        ],
      }}
    >
      <Button type="text" icon={<UserOutlined />}>
        {user?.displayName || intl.formatMessage({ id: 'userMenu.guest' })}
      </Button>
    </Dropdown>
  );
}
