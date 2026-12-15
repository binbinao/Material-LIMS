import { Button, Card, Form, Input, Space, Typography, Divider, App } from 'antd';
import { UserOutlined, LockOutlined, LoginOutlined, ThunderboltOutlined } from '@ant-design/icons';
import { useState } from 'react';
import { history, useModel } from '@umijs/max';
import { login } from '@/services/requestService';
import { apiRequest, unwrapEnvelope } from '@/services/transport';
import { clearDevIdentity, setDevIdentity } from '@/services/transport/devIdentity';
import { designTokens } from '@/theme';

const { Title, Text, Paragraph } = Typography;

const Login: React.FC = () => {
  const { message } = App.useApp();
  const { setInitialState } = useModel('@@initialState');
  const [loginForm] = Form.useForm();
  const [devForm] = Form.useForm();
  const [submitting, setSubmitting] = useState(false);
  const isDev = process.env.NODE_ENV !== 'production';

  /**
   * Manual password login. Default password for every seeded account
   * is "password" (V15). The server sets the LIMS_TOKEN auth cookie
   * and returns {token, user, expiresInHours}; we mirror the user
   * into initialState so the rest of the UI can read it without a
   * second /auth/me round trip.
   */
  const handleLogin = async (values: { loginId: string; password: string }) => {
    setSubmitting(true);
    try {
      // R<T> unwrapping and non-200 handling belong to the transport seam.
      const user = unwrapEnvelope<{ user: API.CurrentUser }>(
        await login(values.loginId, values.password),
      ).user;
      if (!user) {
        message.error('Login failed: no user');
        return;
      }
      // Clear any stale dev marker from a prior quick-login session so
      // the interceptor stops sending X-Dev-User. One shared interface.
      clearDevIdentity();
      await setInitialState((s: any) => ({ ...s, currentUser: user }));
      message.success('Welcome, ' + user.displayName);
      const params = new URLSearchParams(window.location.search);
      const redirect = params.get('redirect') || '/';
      history.push(redirect);
    } catch (e: any) {
      message.error(e?.message || 'Login error');
    } finally {
      setSubmitting(false);
    }
  };

  /**
   * Dev quick login: the DevAuthFilter on the backend synthesizes a
   * principal from the X-Dev-User header without a real JWT, so we
   * just hit /auth/me with the chosen username. Kept for tests, demos,
   * and smoke probes — production builds hide it via the isDev guard
   * below.
   */
  const handleDevLogin = async (values: { username: string }) => {
    try {
      // The explicit alias travels through the same gated seam as every
      // other request; apiRequest unwraps R<T> and normalizes auth errors.
      const me = await apiRequest<API.CurrentUser>('/api/v1/auth/me', {
        headers: { Accept: 'application/json', 'X-Dev-User': values.username },
      });
      if (!me?.id) {
        message.error('Dev login failed: no user');
        return;
      }
      setDevIdentity(values.username);
      await setInitialState((s: any) => ({ ...s, currentUser: me }));
      message.success('Logged in as ' + me.displayName);
      const params = new URLSearchParams(window.location.search);
      const redirect = params.get('redirect') || '/';
      history.push(redirect);
    } catch (e: any) {
      message.error(e?.message || 'Dev login error');
    }
  };

  return (
    <div style={{
      display: 'flex', justifyContent: 'center', alignItems: 'center',
      minHeight: '100vh', background: designTokens.color.background,
    }}>
      <Card
        style={{
          width: 420,
          borderRadius: designTokens.borderRadius.xl,
          boxShadow: designTokens.shadow.card,
        }}
      >
        <div style={{ textAlign: 'center', marginBottom: 32 }}>
          <Title level={2} style={{ marginBottom: 8 }}>Material LIMS</Title>
          <Text type="secondary">Laboratory Information Management System</Text>
        </div>

        <Space direction="vertical" size="middle" style={{ width: '100%' }}>
          <Form
            form={loginForm}
            layout="vertical"
            onFinish={handleLogin}
            initialValues={isDev ? { loginId: 'admin', password: 'password' } : undefined}
            style={{ width: '100%' }}
          >
            <Form.Item
              name="loginId"
              label="Username"
              rules={[{ required: true, message: 'Enter a username' }]}
            >
              <Input prefix={<UserOutlined />} placeholder="admin" autoComplete="username" />
            </Form.Item>
            <Form.Item
              name="password"
              label="Password"
              rules={[{ required: true, message: 'Enter a password' }]}
            >
              <Input.Password
                prefix={<LockOutlined />}
                placeholder="password"
                autoComplete="current-password"
              />
            </Form.Item>
            <Button
              type="primary"
              htmlType="submit"
              block
              icon={<LoginOutlined />}
              loading={submitting}
            >
              Sign in
            </Button>
          </Form>

          <Paragraph type="secondary" style={{ textAlign: 'center', fontSize: 12, marginBottom: 0 }}>
            Default password is <code>password</code> for every seeded account. Change it
            from your account settings after first sign-in.
          </Paragraph>

          {isDev && (
            <>
              <Divider style={{ margin: '8px 0' }}>
                <Text type="secondary" style={{ fontSize: 12 }}>Dev Quick Login</Text>
              </Divider>
              <Form
                form={devForm}
                layout="vertical"
                onFinish={handleDevLogin}
                initialValues={{ username: 'admin' }}
                style={{ width: '100%' }}
              >
                <Form.Item
                  name="username"
                  label={<Text type="secondary" style={{ fontSize: 12 }}>Username</Text>}
                  rules={[{ required: true, message: 'Enter a username' }]}
                >
                  <Input prefix={<ThunderboltOutlined />} placeholder="admin" autoComplete="username" />
                </Form.Item>
                <Button
                  type="default"
                  htmlType="submit"
                  block
                >
                  Dev Login (no password)
                </Button>
                <Paragraph type="secondary" style={{ fontSize: 11, marginTop: 8, marginBottom: 0 }}>
                  DevAuthFilter auto-injects roles for the user. Try
                  <code> admin</code>, <code>manager</code>, <code>engineer</code>, or <code>requester</code>.
                </Paragraph>
              </Form>
            </>
          )}
        </Space>
      </Card>
    </div>
  );
};

export default Login;
