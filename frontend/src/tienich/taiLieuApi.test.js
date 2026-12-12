import test from 'node:test';
import assert from 'node:assert/strict';
import { tachEndpoint, taoUrlEndpoint, urlSwagger } from './taiLieuApi.js';

test('Chỉ liệt kê operation HTTP, phân biệt API nội bộ và gộp tham số', () => {
  const spec = { paths: {
    '/api/v1/users/{id}': { parameters: [{ in: 'path', name: 'id', required: true }],
      get: { operationId: 'user', parameters: [{ in: 'query', name: 'page' }] },
      put: { operationId: 'update' } },
    '/internal/v1/users/{id}/contact': { 'x-internal': true, get: { operationId: 'contact' } },
  } };
  const items = tachEndpoint(spec, 'user');
  assert.equal(items.length, 3);
  assert.equal(items[0].parameters.length, 2);
  assert.equal(items[2].internal, true);
});

test('URL mã hóa giá trị đường dẫn, truy vấn và phát hiện tham số thiếu', () => {
  const endpoint = { path: '/api/v1/courts/{id}', parameters: [{ in: 'query', name: 'date', required: true }] };
  assert.deepEqual(taoUrlEndpoint(endpoint, {}, 'http://localhost:5173').missing, ['id', 'date']);
  const result = taoUrlEndpoint(endpoint, { 'path:id': 'sân/1', 'query:date': '2026-12-12' }, 'http://localhost:5173');
  assert.equal(result.url, 'http://localhost:5173/api/v1/courts/s%C3%A2n%2F1?date=2026-12-12');
  assert.equal(result.missing.length, 0);
});

test('Không tạo URL mở trực tiếp API nội bộ và liên kết đúng operation Swagger', () => {
  assert.equal(taoUrlEndpoint({ internal: true }, {}, 'http://localhost:5173').url, '');
  assert.equal(urlSwagger({ service: 'user', tags: ['nguoi-dung'], operationId: 'me' }), '/api/v1/docs/user/swagger#/nguoi-dung/me');
});
