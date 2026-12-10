// Tiện ích CSRF dùng chung. Trang cần có 3 thẻ meta:
// <meta name="_csrf" th:content="${_csrf.token}">
// <meta name="_csrf_header" th:content="${_csrf.headerName}">
// <meta name="_csrf_parameter" th:content="${_csrf.parameterName}">

function csrfMeta(name) {
    const el = document.querySelector('meta[name="' + name + '"]');
    return el ? el.getAttribute('content') : null;
}

// Header kèm token, dùng cho fetch POST: headers: csrfHeaders({ 'Content-Type': 'application/json' })
function csrfHeaders(extra) {
    const headers = Object.assign({}, extra || {});
    const token = csrfMeta('_csrf');
    const header = csrfMeta('_csrf_header');
    if (token && header) {
        headers[header] = token;
    }
    return headers;
}

// Gửi POST tới url bằng form ẩn (thay cho window.location.href khi xóa dữ liệu)
function postTo(url) {
    const form = document.createElement('form');
    form.method = 'post';
    form.action = url;
    const token = csrfMeta('_csrf');
    const param = csrfMeta('_csrf_parameter');
    if (token && param) {
        const input = document.createElement('input');
        input.type = 'hidden';
        input.name = param;
        input.value = token;
        form.appendChild(input);
    }
    document.body.appendChild(form);
    form.submit();
}
