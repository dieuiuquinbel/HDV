export const DICH_VU_API = [
  { id: 'user', name: 'Người dùng', port: 8081, description: 'Tài khoản, đăng nhập và xác minh OTP' },
  { id: 'court', name: 'Sân thể thao', port: 8082, description: 'Cơ sở, sân, giờ hoạt động và bảng giá' },
  { id: 'booking', name: 'Đặt sân', port: 8083, description: 'Đơn đặt, khung giờ, voucher và check-in' },
  { id: 'payment', name: 'Thanh toán', port: 8084, description: 'Giao dịch, ví, hoàn tiền và hóa đơn' },
  { id: 'notification', name: 'Thông báo', port: 8085, description: 'Hộp thư thông báo và trạng thái đã đọc' },
];

export const PHUONG_THUC_API = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD', 'OPTIONS', 'TRACE'];
export const GOC_API = (import.meta.env?.VITE_API_GATEWAY_URL || '/api/v1').replace(/\/+$/, '');

export function urlTaiLieu(service, type = 'openapi') {
  return `${GOC_API}/docs/${service}/${type}`;
}

export function tachEndpoint(document, service) {
  return Object.entries(document.paths || {}).flatMap(([path, item]) =>
    PHUONG_THUC_API.filter(method => item[method.toLowerCase()]).map(method => {
      const operation = item[method.toLowerCase()];
      return {
        ...operation, service, method, path,
        id: `${method} ${path}`,
        internal: item['x-internal'] === true || path.startsWith('/internal/'),
        parameters: [...(item.parameters || []), ...(operation.parameters || [])]
          .map(parameter => giaiThamChieu(document, parameter))
          .filter((parameter, index, all) => all.findLastIndex(p => p.name === parameter.name && p.in === parameter.in) === index),
        summary: operation.summary || operation.operationId || 'Xem thông tin API',
      };
    })
  );
}

export function giaiThamChieu(document, value) {
  if (!value?.$ref?.startsWith('#/')) return value;
  return value.$ref.slice(2).split('/').reduce((node, key) => node?.[key.replace(/~1/g, '/').replace(/~0/g, '~')], document) || value;
}

export function taoUrlEndpoint(endpoint, values = {}, origin = window.location.origin) {
  if (endpoint.internal) return { url: '', missing: [], internal: true };
  const missing = [];
  const path = endpoint.path.replace(/\{([^}]+)\}/g, (_, name) => {
    const value = values[`path:${name}`]?.trim();
    if (!value) missing.push(name);
    return value ? encodeURIComponent(value) : `{${name}}`;
  });
  const suffix = path.startsWith('/api/v1/') ? path.slice('/api/v1'.length) : path;
  const url = new URL(`${GOC_API}${suffix}`, origin);
  for (const parameter of endpoint.parameters || []) {
    if (parameter.in !== 'query') continue;
    const value = values[`query:${parameter.name}`]?.trim();
    if (parameter.required && !value) missing.push(parameter.name);
    if (value) url.searchParams.set(parameter.name, value);
  }
  return { url: url.href, missing, internal: false };
}

export function urlSwagger(endpoint) {
  const tag = endpoint.tags?.[0];
  const fragment = tag && endpoint.operationId
    ? `#/${encodeURIComponent(tag.replace(/ /g, '_'))}/${encodeURIComponent(endpoint.operationId)}` : '';
  return `${urlTaiLieu(endpoint.service, 'swagger')}${fragment}`;
}
