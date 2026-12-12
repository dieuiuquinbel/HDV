import React, { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { BookOpen, Check, ChevronDown, Copy, ExternalLink, RefreshCw, Search, Server } from 'lucide-react';
import { DICH_VU_API, GOC_API, PHUONG_THUC_API, giaiThamChieu, tachEndpoint, taoUrlEndpoint, urlSwagger, urlTaiLieu } from '../tienich/taiLieuApi';
import './TrangTaiLieuApi.css';

function ChiTietEndpoint({ endpoint, document }) {
  const [values, setValues] = useState({});
  const [copyState, setCopyState] = useState('');
  const { url, missing } = taoUrlEndpoint(endpoint, values);
  const parameters = endpoint.parameters.filter(p => p.in === 'path' || p.in === 'query');
  const body = giaiThamChieu(document, endpoint.requestBody);
  const shareUrl = new URL('/api-docs', window.location.origin);
  shareUrl.searchParams.set('service', endpoint.service);
  shareUrl.searchParams.set('endpoint', endpoint.id);

  async function copy(text, kind) {
    try {
      if (!navigator.clipboard?.writeText) throw new Error('clipboard');
      await navigator.clipboard.writeText(text);
      setCopyState(kind);
    } catch {
      setCopyState('error');
    }
  }

  return (
    <div className="api-detail">
      {endpoint.description && <p className="api-description">{endpoint.description}</p>}
      {endpoint.internal ? (
        <p className="api-notice">API nội bộ dành cho các service gọi nhau bằng khóa nội bộ. Gateway không mở đường dẫn này cho trình duyệt.</p>
      ) : (
        <>
          {parameters.length > 0 && <div className="api-parameters">
            {parameters.map(parameter => <label key={`${parameter.in}:${parameter.name}`}>
              <span>{parameter.name}{(parameter.required || parameter.in === 'path') && ' *'} <small>{parameter.in === 'path' ? 'trong đường dẫn' : 'tham số truy vấn'}</small></span>
              <input value={values[`${parameter.in}:${parameter.name}`] || ''}
                placeholder={String(parameter.example ?? parameter.schema?.default ?? parameter.description ?? parameter.schema?.type ?? '')}
                onChange={event => { setValues(old => ({ ...old, [`${parameter.in}:${parameter.name}`]: event.target.value })); setCopyState(''); }} />
            </label>)}
          </div>}
          <label className="api-url"><span>Đường dẫn đầy đủ</span><input aria-label="Đường dẫn đầy đủ" readOnly value={url} onFocus={event => event.target.select()} /></label>
          {missing.length > 0 && <p className="api-help">Nhập tham số bắt buộc: {missing.join(', ')} để mở hoặc sao chép URL.</p>}
          <div className="api-actions">
            {endpoint.method === 'GET' && missing.length === 0 && <a href={url} target="_blank" rel="noreferrer" className="api-primary">Mở API GET <ExternalLink size={14} /></a>}
            <button type="button" disabled={missing.length > 0} onClick={() => copy(url, 'url')}><Copy size={14} />{copyState === 'url' ? 'Đã sao chép URL' : 'Sao chép URL'}</button>
            <a href={urlSwagger(endpoint)} target="_blank" rel="noreferrer">Xem trong Swagger <ExternalLink size={14} /></a>
          </div>
          <p className="api-help">{endpoint.method === 'GET'
            ? 'API yêu cầu đăng nhập hoặc quyền truy cập vẫn kiểm tra phiên hiện tại.'
            : `API này dùng ${endpoint.method}. Mở Swagger và chọn “Try it out” để gửi đúng phương thức, tham số và nội dung yêu cầu.`}</p>
        </>
      )}
      {body && <details className="api-schema"><summary>Nội dung yêu cầu (request body){body.required ? ' — bắt buộc' : ''}</summary>
        {Object.entries(body.content || {}).map(([type, media]) => <div key={type}><p>{type}</p><pre>{JSON.stringify(giaiThamChieu(document, media.schema) || media, null, 2)}</pre></div>)}
      </details>}
      <div className="api-detail-footer">
        <span>Phản hồi: {Object.keys(endpoint.responses || {}).join(', ') || 'Xem Swagger'}</span>
        <button type="button" onClick={() => copy(shareUrl.href, 'share')}>{copyState === 'share' ? <Check size={14} /> : <Copy size={14} />}{copyState === 'share' ? 'Đã chép liên kết' : 'Chép liên kết mục này'}</button>
      </div>
      <p role="status" className="api-help">{copyState === 'error' ? 'Trình duyệt chưa cho phép sao chép. Bạn có thể chọn và chép đường dẫn ở ô phía trên.' : ''}</p>
    </div>
  );
}

export default function TrangTaiLieuApi() {
  const [params, setParams] = useSearchParams();
  const [documents, setDocuments] = useState({});
  const [states, setStates] = useState({});
  const [query, setQuery] = useState('');
  const [method, setMethod] = useState('ALL');
  const [scope, setScope] = useState('ALL');
  const [revision, setRevision] = useState(0);
  const service = DICH_VU_API.some(item => item.id === params.get('service')) ? params.get('service') : 'ALL';
  const selected = params.get('endpoint');

  useEffect(() => {
    const controller = new AbortController();
    setStates(Object.fromEntries(DICH_VU_API.map(item => [item.id, 'loading'])));
    setDocuments({});
    DICH_VU_API.forEach(async item => {
      try {
        const response = await fetch(urlTaiLieu(item.id), { credentials: 'include', signal: controller.signal, cache: 'no-store' });
        if (!response.ok) throw new Error('unavailable');
        const document = await response.json();
        if (!document.openapi || !document.paths) throw new Error('invalid-document');
        if (controller.signal.aborted) return;
        setDocuments(old => ({ ...old, [item.id]: document }));
        setStates(old => ({ ...old, [item.id]: 'ready' }));
      } catch {
        if (!controller.signal.aborted) setStates(old => ({ ...old, [item.id]: 'error' }));
      }
    });
    return () => controller.abort();
  }, [revision]);

  const endpoints = useMemo(() => DICH_VU_API.flatMap(item => documents[item.id] ? tachEndpoint(documents[item.id], item.id) : []), [documents]);
  const visible = endpoints.filter(endpoint => (service === 'ALL' || endpoint.service === service)
    && (method === 'ALL' || endpoint.method === method)
    && (scope === 'ALL' || (scope === 'INTERNAL') === endpoint.internal)
    && `${endpoint.path} ${endpoint.summary} ${endpoint.operationId || ''} ${endpoint.tags?.join(' ') || ''}`.toLowerCase().includes(query.trim().toLowerCase()));
  const loading = Object.values(states).includes('loading');
  const failed = DICH_VU_API.filter(item => states[item.id] === 'error');
  const currentService = DICH_VU_API.find(item => item.id === service);

  function changeService(id) {
    setParams(id === 'ALL' ? {} : { service: id });
  }

  function toggleEndpoint(endpoint) {
    setParams(selected === endpoint.id && service === endpoint.service
      ? { service: endpoint.service } : { service: endpoint.service, endpoint: endpoint.id });
  }

  return (
    <div className="api-catalog">
      <header className="api-heading">
        <div><div className="api-title-icon"><BookOpen size={23} /><span>ESportKing / API</span></div>
          <h1>Danh sách API</h1><p>Tra cứu endpoint, lấy đường dẫn và mở đúng chức năng trong Swagger.</p>
        </div>
        <button type="button" onClick={() => setRevision(old => old + 1)} disabled={loading} className="api-refresh"><RefreshCw size={16} className={loading ? 'api-spinning' : ''} />{loading ? 'Đang tải tài liệu' : 'Tải lại tài liệu'}</button>
      </header>

      <div className="api-layout">
        <aside className="api-sidebar" aria-label="Chọn service">
          <button type="button" className={service === 'ALL' ? 'api-service active' : 'api-service'} onClick={() => changeService('ALL')}><span>Tất cả service</span><strong>{endpoints.length}</strong></button>
          {DICH_VU_API.map(item => <button type="button" key={item.id} className={service === item.id ? 'api-service active' : 'api-service'} onClick={() => changeService(item.id)}>
            <span><b>{item.name}</b><small>{item.id}-service · {item.port}</small></span>
            <span className={`api-service-status ${states[item.id] || 'loading'}`} aria-label={states[item.id] === 'ready' ? 'Đã tải' : states[item.id] === 'error' ? 'Chưa kết nối' : 'Đang tải'}>{states[item.id] === 'ready' ? endpoints.filter(e => e.service === item.id).length : states[item.id] === 'error' ? '!' : '…'}</span>
          </button>)}
          <div className="api-gateway-note"><Server size={20} /><strong>API Gateway · 8080</strong><code>{GOC_API}</code><p>6 service gồm Gateway và 5 service nghiệp vụ. Các API công khai bên dưới đi qua Gateway.</p></div>
          <p className="api-sidebar-help">GET: đọc dữ liệu<br />POST: gửi hoặc tạo mới<br />PUT / PATCH: cập nhật<br />DELETE: xóa dữ liệu</p>
        </aside>

        <section className="api-list" aria-label="Danh sách endpoint">
          <div className="api-list-heading"><div><h2>{currentService ? currentService.name : 'Toàn bộ endpoint'}</h2><p>{currentService ? currentService.description : 'Tài liệu lấy trực tiếp từ OpenAPI của từng service.'}</p></div>
            {currentService && <a className="api-swagger-link" href={urlTaiLieu(service, 'swagger')} target="_blank" rel="noreferrer">Swagger <ExternalLink size={15} /></a>}
          </div>
          <div className="api-filters">
            <label className="api-search"><Search size={18} /><input aria-label="Tìm API" placeholder="Tìm đường dẫn, tên API…" value={query} onChange={event => setQuery(event.target.value)} /></label>
            <select aria-label="Lọc phương thức HTTP" value={method} onChange={event => setMethod(event.target.value)}><option value="ALL">Mọi phương thức</option>{PHUONG_THUC_API.map(item => <option key={item}>{item}</option>)}</select>
            <select aria-label="Lọc phạm vi API" value={scope} onChange={event => setScope(event.target.value)}><option value="ALL">Mọi phạm vi</option><option value="PUBLIC">Qua Gateway</option><option value="INTERNAL">Nội bộ</option></select>
          </div>
          {failed.length > 0 && <div role="status" className="api-load-error">Chưa tải được: {failed.map(item => `${item.id}-service`).join(', ')}. Kiểm tra Gateway và các service đang chạy, sau đó chọn “Tải lại tài liệu”.</div>}
          <div className="api-list-meta" aria-live="polite"><span>{visible.length} endpoint{loading ? ' · đang tải thêm…' : ''}</span><span>Chọn một dòng để xem đường dẫn và tham số</span></div>
          <div className="api-endpoints">
            {visible.map(endpoint => {
              const expanded = selected === endpoint.id && service === endpoint.service;
              return <article key={`${endpoint.service}:${endpoint.id}`} className={`api-endpoint${expanded ? ' expanded' : ''}`}>
                <button type="button" className="api-endpoint-toggle" aria-expanded={expanded} onClick={() => toggleEndpoint(endpoint)}>
                  <span className={`api-method method-${endpoint.method.toLowerCase()}`}>{endpoint.method}</span>
                  <span className="api-endpoint-name"><code>{endpoint.path}</code><span>{endpoint.summary}</span></span>
                  <span className="api-endpoint-service">{endpoint.internal ? 'Nội bộ' : endpoint.service}</span><ChevronDown size={17} className={expanded ? 'rotated' : ''} />
                </button>
                {expanded && <ChiTietEndpoint key={`${endpoint.service}:${endpoint.id}`} endpoint={endpoint} document={documents[endpoint.service]} />}
              </article>;
            })}
            {visible.length === 0 && <div className="api-empty"><BookOpen size={32} /><h3>{loading ? 'Đang lấy danh sách API…' : endpoints.length ? 'Không tìm thấy API phù hợp' : 'Chưa có tài liệu để hiển thị'}</h3><p>{endpoints.length ? 'Thử đổi từ khóa hoặc bộ lọc.' : 'Khởi động backend bằng run_all.bat hoặc Docker Compose rồi tải lại tài liệu.'}</p></div>}
          </div>
        </section>
      </div>
    </div>
  );
}
