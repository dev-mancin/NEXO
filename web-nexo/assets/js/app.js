/* NEXO Web · inventario y ventas sobre Supabase (REST + Auth). Sin dependencias. */
(() => {
'use strict';

const C = window.NEXO;
const LS = window.localStorage;
const S = { perfil: null, tab: 'resumen', productos: [], categorias: [], cart: [], cat: null, q: '', metodo: C.metodos[0] };

/* ---------- utilidades ---------- */
const $ = (s, r = document) => r.querySelector(s);
const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (m) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
const money = (n) => C.moneda + Number(n || 0).toFixed(2);
const cap = (s) => (s ? s.charAt(0).toUpperCase() + s.slice(1) : '');
const num = (n) => (n == null ? '' : Number(n).toFixed(2));
const fmtFecha = (iso) => (iso ? new Date(iso).toLocaleString('es-PE', { timeZone: C.zona, day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' }) : '');
const hoyISO = () => new Date().toLocaleDateString('en-CA', { timeZone: C.zona });
const stamp = () => new Date().toISOString().slice(0, 16).replace(/[-:T]/g, '').replace(/^(\d{8})(\d{4})$/, '$1_$2');
const loading = () => '<div class="spin"></div>';
const SV = (d) => '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' + d + '</svg>';
const IC = {
  sun: SV('<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>'),
  moon: SV('<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/>'),
  dots: SV('<circle cx="12" cy="5" r="1.3"/><circle cx="12" cy="12" r="1.3"/><circle cx="12" cy="19" r="1.3"/>'),
  home: SV('<path d="M3 12l9-8 9 8M5 10v10h14V10"/>'),
  plus: SV('<circle cx="12" cy="12" r="9"/><path d="M12 8v8M8 12h8"/>'),
  box: SV('<path d="M21 8l-9-5-9 5 9 5 9-5zM3 8v8l9 5 9-5V8M12 13v8"/>'),
  list: SV('<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>'),
  users: SV('<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.4c2 .7 3.5 2.5 3.5 5.6"/>'),
  bell: SV('<path d="M6 9a6 6 0 1 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9zM10 20a2 2 0 0 0 4 0"/>'),
  cash: SV('<rect x="2.5" y="6" width="19" height="12" rx="2.5"/><circle cx="12" cy="12" r="2.8"/><path d="M6 9.5v.01M18 14.5v.01"/>'),
  shop: SV('<path d="M3 9l1.5-5h15L21 9M3 9h18M3 9v11h18V9M9 20v-6h6v6"/>'),
};
const RUBROS = ['Ferretería', 'Bodega / Minimarket', 'Restaurante / Cafetería', 'Farmacia / Botica', 'Ropa y calzado', 'Librería / Papelería',
  'Panadería / Pastelería', 'Electrónica / Celulares', 'Belleza / Peluquería', 'Taller / Repuestos', 'Servicios', 'Otro'];
const TIPOS_ANUNCIO = { actualizacion: 'Actualización', aviso: 'Aviso', mantenimiento: 'Mantenimiento', novedad: 'Novedad' };
const iconTema = () => (document.documentElement.dataset.theme === 'dark' ? IC.sun : IC.moon);
const origen = () => location.origin + location.pathname;

function toast(msg, tipo = '') {
  const t = document.createElement('div');
  t.className = 'toast ' + tipo; t.textContent = msg;
  $('#toasts').appendChild(t);
  setTimeout(() => t.remove(), tipo === 'err' ? 5000 : 2600);
}

/* ---------- sesión y API ---------- */
let ses = null;
try { ses = JSON.parse(LS.getItem('nexo_ses') || 'null'); } catch (e) { ses = null; }
const saveSes = (s) => { ses = s; if (s) LS.setItem('nexo_ses', JSON.stringify(s)); else LS.removeItem('nexo_ses'); };

function traducir(msg, code) {
  msg = msg || '';
  const m = msg.toLowerCase();
  if (msg.includes('Invalid login credentials')) return 'Correo o contraseña incorrectos';
  if (msg.includes('Email not confirmed')) return 'Confirma tu correo antes de ingresar (revisa tu bandeja y spam)';
  if (msg.includes('already registered')) return 'Ese correo ya está registrado';
  if (msg.includes('different from the old')) return 'La nueva contraseña debe ser distinta a la anterior';
  if (msg.includes('at least')) return 'La contraseña debe tener al menos 6 caracteres';
  if (m.includes('invalid totp') || m.includes('invalid mfa')) return 'Código incorrecto o vencido. Escribe el código actual de tu app Authenticator';
  if (m.includes('enroll is disabled') || m.includes('mfa') && m.includes('disabled')) return 'La verificación en dos pasos no está activada en el servidor';
  if (m.includes('rate limit')) return 'Límite de correos alcanzado. Intenta de nuevo en un rato';
  if (m.includes('invalid format') || m.includes('invalid email')) return 'Correo no válido';
  if (msg.includes('row-level security') || code === 403) return 'No tienes permiso para esta acción';
  if (msg.includes('violates foreign key')) return 'No se puede eliminar: tiene registros asociados';
  if (msg) return msg;
  return code === 401 ? 'Sesión expirada, vuelve a ingresar' : 'Error del servidor (' + code + ')';
}

let refrescando = null;
function refrescar() {
  if (!ses || !ses.refresh) return Promise.reject(new Error('Sesión expirada, vuelve a ingresar'));
  if (!refrescando) {
    refrescando = (async () => {
      const r = await fetch(C.url + 'auth/v1/token?grant_type=refresh_token', {
        method: 'POST', headers: { apikey: C.key, 'Content-Type': 'application/json' }, body: JSON.stringify({ refresh_token: ses.refresh }),
      });
      const j = await r.json().catch(() => ({}));
      if (!r.ok || !j.access_token) { saveSes(null); throw new Error('Sesión expirada, vuelve a ingresar'); }
      saveSes({ access: j.access_token, refresh: j.refresh_token, uid: (j.user && j.user.id) || ses.uid });
    })().finally(() => { refrescando = null; });
  }
  return refrescando;
}

/** bearer: undefined = token de sesión; false = sin Authorization (login/registro); string = token explícito. */
async function api(path, { method = 'GET', body, headers = {}, bearer, retry = true } = {}) {
  const h = Object.assign({ apikey: C.key, 'Content-Type': 'application/json' }, headers);
  if (bearer !== false) h.Authorization = 'Bearer ' + (bearer || (ses && ses.access) || '');
  else delete h.Authorization;
  if (method !== 'GET' && path.startsWith('rest/v1/') && !path.startsWith('rest/v1/rpc/') && !h.Prefer) h.Prefer = 'return=minimal';
  let r;
  try { r = await fetch(C.url + path, { method, headers: h, body: body === undefined ? undefined : JSON.stringify(body) }); }
  catch (e) { throw new Error('Sin conexión. Revisa tu internet.'); }
  if (r.status === 401 && retry && bearer === undefined && ses && ses.refresh) {
    await refrescar();
    return api(path, { method, body, headers, retry: false });
  }
  const txt = await r.text();
  let j = null;
  try { j = txt ? JSON.parse(txt) : null; } catch (e) { j = txt; }
  if (!r.ok) {
    const msg = j && typeof j === 'object' ? (j.message || j.msg || j.error_description || j.hint || j.error) : '';
    throw new Error(traducir(msg, r.status));
  }
  return j;
}

/* ---------- tema ---------- */
function tema() { return document.documentElement.dataset.theme; }
function toggleTema() {
  const t = tema() === 'dark' ? 'light' : 'dark';
  document.documentElement.dataset.theme = t; LS.setItem('nexo_tema', t);
  document.querySelectorAll('[data-a="tema"]').forEach((b) => { b.innerHTML = iconTema(); });
}

/* ---------- modal, confirmaciones ---------- */
function modal(html, wide) {
  closeModal();
  const m = document.createElement('div');
  m.className = 'modal-back';
  m.innerHTML = '<div class="modal ' + (wide ? 'wide' : '') + '" role="dialog">' + html + '</div>';
  m.addEventListener('mousedown', (e) => { if (e.target === m) closeModal(); });
  document.body.appendChild(m); document.body.classList.add('noscroll');
  const f = m.querySelector('input:not([type=checkbox]),select,textarea'); if (f && matchMedia('(pointer:fine)').matches) f.focus();
  return m;
}
function closeModal() {
  const m = $('.modal-back');
  if (m) { const cb = m._onclose; m._onclose = null; m.remove(); if (cb) cb(); }
  document.body.classList.remove('noscroll');
}
function ask(titulo, msg, { input = false, placeholder = '', okText = 'Aceptar', danger = false } = {}) {
  return new Promise((res) => {
    const m = modal('<h3>' + esc(titulo) + '</h3><p class="muted">' + esc(msg) + '</p>' +
      (input ? '<input id="askv" class="inp" placeholder="' + esc(placeholder) + '">' : '') +
      '<div class="row end"><button class="btn ghost" data-ask="0">Cancelar</button><button class="btn ' + (danger ? 'danger' : '') + '" data-ask="1">' + esc(okText) + '</button></div>');
    m._onclose = () => res(null);
    m.addEventListener('click', (e) => {
      const b = e.target.closest('[data-ask]'); if (!b) return;
      const v = b.dataset.ask === '1' ? (input ? $('#askv', m).value.trim() : true) : null;
      m._onclose = null; closeModal(); res(v);
    });
  });
}

/* ---------- descargas ---------- */
function bajar(nombre, mime, contenido) {
  const url = URL.createObjectURL(new Blob([contenido], { type: mime }));
  const a = document.createElement('a'); a.href = url; a.download = nombre; document.body.appendChild(a); a.click();
  setTimeout(() => { a.remove(); URL.revokeObjectURL(url); }, 1000);
}
const csvEsc = (s) => { s = s == null ? '' : String(s); return /[;"\n\r]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s; };
function bajarCsv(nombre, filas) {
  bajar('NEXO_' + nombre + '_' + stamp() + '.csv', 'text/csv;charset=utf-8', '﻿sep=;\r\n' + filas.map((f) => f.map(csvEsc).join(';')).join('\r\n') + '\r\n');
}

/* ---------- arranque ---------- */
async function boot() {
  // Enlaces de Supabase (recuperar contraseña / confirmar correo) llegan en el #fragmento
  const hash = new URLSearchParams(location.hash.replace(/^#/, ''));
  if (hash.get('access_token') || hash.get('error_description')) {
    history.replaceState(null, '', location.pathname + location.search);
    if (hash.get('error_description')) { renderLogin(); toast('El enlace no es válido o ya venció. Pide uno nuevo.', 'err'); return; }
    if (hash.get('type') === 'recovery') { renderNuevaClave(hash.get('access_token')); return; }
    saveSes({ access: hash.get('access_token'), refresh: hash.get('refresh_token'), uid: null }); // confirmación de correo
  }
  cargarCfg();
  if (ses && ses.access) {
    try { await entrar(); return; }
    catch (e) { if (ses) toast(e.message, 'err'); }
  }
  renderLogin();
}

/* ---------- versión de la app (pública) ---------- */
async function cargarCfg() {
  try {
    const r = await api('rest/v1/app_config?select=*&id=eq.1', { bearer: false });
    S.cfg = r && r[0] ? r[0] : null;
    document.querySelectorAll('[data-apk]').forEach((a) => { a.href = apkUrl(); });
  } catch (e) { /* sin red o sin config: se usa el APK local */ }
}
const apkUrl = () => (S.cfg && /^https:\/\//.test(S.cfg.apk_url || '') ? S.cfg.apk_url : 'NEXO.apk');

/* ---------- sesión, JWT y estado del usuario ---------- */
function jwt(t) { try { return JSON.parse(atob(t.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))); } catch (e) { return {}; } }
const aal = () => (ses && ses.access && jwt(ses.access).aal) || 'aal1';

async function cargarEstado() {
  const e = await api('rest/v1/rpc/mi_estado', { method: 'POST', body: {} });
  if (!e) throw new Error('No se encontró tu perfil');
  S.est = e; S.perfil = e;
  saveSes(Object.assign({}, ses, { uid: e.id }));
}
const esSuper = () => !!(S.est && S.est.es_superadmin);
const esAdmin = () => !!(S.est && S.est.rol === 'administrador');
const modoPlat = () => esSuper() && (S.plat !== false || !S.est.negocio);
const nombreNegocio = () => (S.est && S.est.negocio ? S.est.negocio.nombre : '');

/** Compuerta de seguridad: 2FA (solo administradores) → negocio → aprobación → app. */
async function entrar() {
  await cargarEstado();
  const e = S.est;
  if (e.activo === false && !e.pendiente) { saveSes(null); throw new Error('Tu usuario está desactivado. Habla con el administrador de tu negocio.'); }
  if ((e.es_superadmin || e.rol === 'administrador') && aal() !== 'aal2') return renderMfa();
  if (!e.negocio && !e.es_superadmin) return renderOnboarding();
  if (e.negocio && !e.es_superadmin && e.negocio.estado !== 'aprobado') return renderEspera('negocio');
  if (e.pendiente) return renderEspera('miembro');
  S.tab = null; S.cart = [];
  renderShell();
  cargarAnuncios();
}

function salir() { saveSes(null); S.perfil = null; S.est = null; S.cart = []; S.tab = null; S.plat = undefined; renderLogin(); }

/* ---------- login / registro / recuperar ---------- */
function logoHtml() { return '<div class="logo-nx">NX</div>'; }

function renderLogin(modo = 'login') {
  $('#app').innerHTML = '<div class="auth"><div class="box glass">' +
    '<div class="brand">' + logoHtml() + '<div><h2>NEXO</h2><div class="muted small">Inventario y ventas</div></div></div>' +
    '<div class="tabs2"><button class="' + (modo === 'login' ? 'on' : '') + '" data-a="modo" data-m="login">Ingresar</button>' +
    '<button class="' + (modo === 'signup' ? 'on' : '') + '" data-a="modo" data-m="signup">Crear cuenta</button></div>' +
    '<form data-f="' + modo + '" autocomplete="on">' +
    (modo === 'signup' ? '<label class="f">Nombre</label><input class="inp" name="nombre" required maxlength="60" autocomplete="name">' : '') +
    '<label class="f">Correo electrónico</label><input class="inp" type="email" name="email" required autocomplete="email">' +
    '<label class="f">Contraseña</label><input class="inp" type="password" name="clave" required minlength="6" autocomplete="' + (modo === 'login' ? 'current-password' : 'new-password') + '">' +
    '<button class="btn block" style="margin-top:16px">' + (modo === 'login' ? 'Ingresar' : 'Crear cuenta') + '</button></form>' +
    (modo === 'login' ? '<p class="right small" style="margin:12px 0 0"><button class="lnk" data-a="olvide">¿Olvidaste tu contraseña?</button></p>'
      : '<p class="muted small" style="margin-bottom:0">Te enviaremos un correo para confirmar tu cuenta. Después podrás <b>crear tu negocio</b> (lo aprueba el administrador de NEXO) o <b>unirte a uno</b> con el código que te dé tu administrador.</p>') +
    '<p style="margin:14px 0 0"><a class="btn soft block" data-apk style="display:block;text-align:center;text-decoration:none" href="' + esc(apkUrl()) + '" download>Descargar app para Android (APK)</a></p>' +
    '<p class="right" style="margin:14px 0 0"><button class="icon-btn" data-a="tema" title="Cambiar tema" aria-label="Cambiar tema">' + iconTema() + '</button></p>' +
    '</div></div>';
}

function renderNuevaClave(token) {
  $('#app').innerHTML = '<div class="auth"><div class="box glass"><div class="brand">' + logoHtml() + '<div><h2>Contraseña nueva</h2><div class="muted small">Elige una contraseña para tu cuenta</div></div></div>' +
    '<form data-f="nuevaclave" data-token="' + esc(token) + '"><label class="f">Contraseña nueva</label><input class="inp" type="password" name="c1" required minlength="6" autocomplete="new-password">' +
    '<label class="f">Repite la contraseña</label><input class="inp" type="password" name="c2" required minlength="6" autocomplete="new-password">' +
    '<button class="btn block" style="margin-top:16px">Guardar contraseña</button></form></div></div>';
}

const F = {}; // formularios
const H = {}; // clics

F.login = async (f) => {
  const j = await api('auth/v1/token?grant_type=password', { method: 'POST', bearer: false, body: { email: f.email.value.trim(), password: f.clave.value } });
  saveSes({ access: j.access_token, refresh: j.refresh_token, uid: j.user && j.user.id });
  await entrar();
};
F.signup = async (f) => {
  const j = await api('auth/v1/signup?redirect_to=' + encodeURIComponent(origen()), {
    method: 'POST', bearer: false, body: { email: f.email.value.trim(), password: f.clave.value, data: { nombre: f.nombre.value.trim() } },
  });
  if (j && j.access_token) { // si Supabase no exige confirmar correo
    saveSes({ access: j.access_token, refresh: j.refresh_token, uid: j.user && j.user.id }); await entrar(); return;
  }
  renderLogin('login'); toast('Cuenta creada. Revisa tu correo (y spam) para confirmarla.', 'ok');
};
F.nuevaclave = async (f) => {
  if (f.c1.value !== f.c2.value) throw new Error('Las contraseñas no coinciden');
  await api('auth/v1/user', { method: 'PUT', bearer: f.dataset.token, body: { password: f.c1.value } });
  saveSes(null); renderLogin('login'); toast('Contraseña actualizada. Ya puedes ingresar.', 'ok');
};
F.recuperar = async (f) => {
  await api('auth/v1/recover?redirect_to=' + encodeURIComponent(origen()), { method: 'POST', bearer: false, body: { email: f.email.value.trim() } });
  closeModal(); toast('Si el correo está registrado, te enviamos un enlace. Revisa también spam.', 'ok');
};
H.modo = (el) => renderLogin(el.dataset.m);
H.olvide = () => modal('<h3>Recuperar contraseña</h3><p class="muted">Escribe tu correo y te enviaremos un enlace para crear una contraseña nueva.</p>' +
  '<form data-f="recuperar"><input class="inp" type="email" name="email" placeholder="Correo electrónico" required><div class="row end"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn">Enviar enlace</button></div></form>');
H.cerrar = () => closeModal();
H.tema = () => toggleTema();

/* ---------- estructura principal ---------- */
const TABS_NEG = [['resumen', IC.home, 'Resumen'], ['vender', IC.plus, 'Vender'], ['inventario', IC.box, 'Inventario'], ['ventas', IC.list, 'Ventas'], ['caja', IC.cash, 'Caja']];
const TABS_PLAT = [['p-resumen', IC.home, 'Resumen'], ['p-negocios', IC.shop, 'Negocios'], ['p-usuarios', IC.users, 'Usuarios'], ['p-novedades', IC.bell, 'Novedades']];

function renderShell() {
  const plat = modoPlat(), tabs = plat ? TABS_PLAT : TABS_NEG;
  const rol = plat ? 'Plataforma NEXO' : (esAdmin() ? 'Administrador' : 'Vendedor');
  if (!S.tab || !tabs.some((t) => t[0] === S.tab)) S.tab = tabs[0][0];
  $('#app').innerHTML = '<div class="shell"><header class="top glass">' + logoHtml() +
    '<div class="ttl"><b>Hola, ' + esc(cap(S.est.nombre || 'equipo')) + '</b><span class="badge">' + rol + '</span>' +
    (!plat && nombreNegocio() ? ' <span class="muted small">' + esc(nombreNegocio()) + '</span>' : '') + '</div>' +
    '<button class="icon-btn bell" data-a="novedades" title="Novedades" aria-label="Novedades">' + IC.bell + '<span class="dot hidden" id="bdot"></span></button>' +
    '<button class="icon-btn" data-a="tema" title="Cambiar tema" aria-label="Cambiar tema">' + iconTema() + '</button>' +
    '<button class="icon-btn" data-a="menu" title="Menú" aria-label="Menú">' + IC.dots + '</button></header>' +
    '<nav class="nav glass">' + tabs.map((t) => '<button data-a="tab" data-t="' + t[0] + '"><span class="i">' + t[1] + '</span>' + t[2] + '</button>').join('') + '</nav>' +
    '<main id="view"></main></div>';
  irA(S.tab);
  pintarCampana();
}

const VISTAS = {};
async function irA(tab) {
  S.tab = tab;
  document.querySelectorAll('.nav button').forEach((b) => b.classList.toggle('on', b.dataset.t === tab));
  const v = $('#view'); if (!v) return;
  v.innerHTML = loading();
  const my = ++irA.n; irA.n = my;
  try { await VISTAS[tab](v, () => my === irA.n); }
  catch (e) { if (my === irA.n) { v.innerHTML = '<div class="empty">' + esc(e.message) + '<br><br><button class="btn soft" data-a="tab" data-t="' + tab + '">Reintentar</button></div>'; if (!ses) salir(); } }
}
irA.n = 0;
H.tab = (el) => irA(el.dataset.t);

H.menu = () => {
  const it = (a, t) => '<button class="item" style="width:100%;font:inherit;color:inherit;cursor:pointer;text-align:left" data-a="' + a + '"><span class="t">' + t + '</span></button>';
  const plat = modoPlat(), admNeg = esAdmin() && !plat && S.est.negocio;
  modal('<h3>Menú</h3>' +
    (esSuper() && S.est.negocio ? it('cambiar-modo', plat ? 'Ir a mi negocio · ' + esc(nombreNegocio()) : 'Ir al panel de la plataforma') : '') +
    (admNeg ? it('go-gastos', 'Gastos') + it('go-historial', 'Historial de inventario') + it('exportar', 'Exportar a Excel') + it('backup', 'Copia de seguridad') + it('go-equipo', 'Equipo y roles') + it('mi-negocio', 'Mi negocio') : '') +
    it('novedades', 'Novedades y avisos') +
    '<a class="item" data-apk style="text-decoration:none;color:inherit" href="' + esc(apkUrl()) + '" download><span class="t">Descargar app para Android' + (S.cfg ? ' (v' + esc(S.cfg.version_name) + ')' : '') + '</span></a>' +
    it('salir', 'Cerrar sesión'));
};
H['cambiar-modo'] = () => { closeModal(); S.plat = !modoPlat(); S.tab = null; renderShell(); };
H['go-gastos'] = () => { closeModal(); irA('gastos'); };
H['go-historial'] = () => { closeModal(); irA('historial'); };
H['go-equipo'] = () => { closeModal(); irA('equipo'); };
H.salir = async () => { if (await ask('Cerrar sesión', '¿Quieres salir de NEXO?', { okText: 'Salir' })) { closeModal(); salir(); } };

/* ---------- Gráfico de unidades con eje izquierdo adaptable ---------- */
/** Paso entero "bonito" (1, 2, 5, 10, 20, 50…) para tener unas 3-5 marcas. */
function pasoEje(max) {
  const rough = Math.max(1, max) / 4, mag = Math.pow(10, Math.floor(Math.log10(rough))), norm = rough / mag;
  return Math.max(1, Math.round((norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 5 ? 5 : 10) * mag));
}
function graficoUnidades(dias, unidad, plural) {
  const vals = dias.map((d) => Number(d.unidades || 0));
  const max = Math.max(0, ...vals), paso = pasoEje(max), tope = Math.max(paso, Math.ceil(max / paso) * paso);
  const ticks = []; for (let t = paso; t <= tope; t += paso) ticks.push(t);
  const pct = (t) => (t / tope) * 100;
  return '<div class="chart"><div class="yax">' + ticks.map((t) => '<span style="bottom:' + pct(t) + '%">' + t + '</span>').join('') + '<span style="bottom:0">0</span></div>' +
    '<div class="plot">' + ticks.map((t) => '<div class="gl" style="bottom:' + pct(t) + '%"></div>').join('') +
    '<div class="bars">' + dias.map((d, i) => {
      const u = vals[i];
      return '<div class="b" title="' + u + ' ' + (u === 1 ? (unidad || 'producto') : (plural || 'productos')) + '"><i class="' + (i === dias.length - 1 ? 'hoy' : '') + '" style="height:' + (u > 0 ? Math.max(pct(u), 2) : 0.8) + '%">' + (u > 0 ? '<em>' + u + '</em>' : '') + '</i></div>';
    }).join('') + '</div></div><span></span><div class="xl">' + dias.map((d) => {
      const wd = new Date(d.dia + 'T12:00:00').toLocaleDateString('es-PE', { weekday: 'short' });
      return '<span>' + esc(wd.replace('.', '')) + '</span>';
    }).join('') + '</div></div>';
}

/* ---------- Resumen ---------- */
VISTAS.resumen = async (v, vivo) => {
  const r = await api('rest/v1/rpc/resumen_dashboard', { method: 'POST', body: {} });
  if (!vivo()) return;
  const dias = r.ultimos_7_dias || [];
  const kpi = (l, val, s, color) => '<div class="card kpi"><div class="l">' + l + '</div><div class="v" ' + (color ? 'style="color:' + color + '"' : '') + '>' + val + '</div><div class="s">' + s + '</div></div>';
  v.innerHTML = '<div class="kpis">' +
    kpi('Ventas de hoy', money(r.total_hoy), r.ventas_hoy + (r.ventas_hoy === 1 ? ' venta' : ' ventas')) +
    kpi('Ventas del mes', money(r.total_mes), 'acumulado') +
    kpi('Productos activos', r.productos, 'en catálogo') +
    kpi('Stock bajo', r.stock_bajo, 'por reponer', r.stock_bajo > 0 ? 'var(--warn)' : '') +
    kpi('Valor del inventario', money(r.valor_inventario), 'a precio de venta') + '</div>' +
    '<div class="cols"><div class="card"><h3>Productos vendidos · últimos 7 días</h3>' + graficoUnidades(dias) + '</div>' +
    '<div class="card"><h3>Más vendidos (30 días)</h3><div class="list">' + ((r.top_productos || []).map((p) => '<div><span>' + esc(p.nombre) + '</span><b>' + p.unidades + ' u.</b></div>').join('') || '<div class="muted">Aún no hay ventas</div>') + '</div></div>' +
    ((r.stock_bajo_lista || []).length ? '<div class="card"><h3>Por agotarse</h3><div class="list">' + r.stock_bajo_lista.map((p) => '<div><span>' + esc(p.nombre) + '</span><span class="badge ' + (p.stock <= 0 ? 'danger' : 'warn') + '">' + p.stock + ' / mín. ' + p.stock_minimo + '</span></div>').join('') + '</div></div>' : '') + '</div>';
};

/* ---------- Vender ---------- */
async function cargarCatalogo() {
  const [p, c] = await Promise.all([
    api('rest/v1/productos?select=*&activo=eq.true&order=nombre.asc'),
    api('rest/v1/categorias?select=id,nombre&order=nombre.asc'),
  ]);
  S.productos = p || []; S.categorias = c || [];
  // ajusta el carrito al stock actual
  S.cart = S.cart.filter((l) => { const pr = S.productos.find((x) => x.id === l.id); if (!pr || pr.stock <= 0) return false; l.stock = pr.stock; l.precio = pr.precio; l.nombre = pr.nombre; if (l.qty > pr.stock) l.qty = pr.stock; return true; });
}
const enCarrito = (id) => { const l = S.cart.find((x) => x.id === id); return l ? l.qty : 0; };
const totalCarrito = () => S.cart.reduce((t, l) => t + l.precio * l.qty, 0);
const cuentaCarrito = () => S.cart.reduce((t, l) => t + l.qty, 0);

VISTAS.vender = async (v, vivo) => {
  S.caja = await api('rest/v1/rpc/resumen_caja', { method: 'POST', body: {} }); if (!vivo()) return;
  if (!S.caja) {
    v.innerHTML = '<div class="card center-card"><div class="big-ic">' + IC.cash + '</div><h3>Abre tu caja para vender</h3><p class="muted">Registra con cuánto efectivo empiezas el turno. Al terminar, cierras la caja y cuadras lo vendido.</p>' +
      '<button class="btn" data-a="tab" data-t="caja">Ir a Caja</button></div>';
    return;
  }
  await cargarCatalogo(); if (!vivo()) return;
  v.innerHTML = '<div class="cajabar"><span>Caja abierta · ' + S.caja.n_ventas + (S.caja.n_ventas === 1 ? ' venta' : ' ventas') + ' · ' + money(S.caja.total_ventas) + '</span><button class="lnk" data-a="tab" data-t="caja">Ver / cerrar</button></div>' +
    '<div class="toolbar"><input class="inp" id="q" placeholder="Buscar producto…" value="' + esc(S.q) + '" autocomplete="off"></div>' +
    '<div class="chips" id="chips"></div><div id="grid"></div><div id="cartbar"></div>';
  $('#q').addEventListener('input', (e) => { S.q = e.target.value.trim().toLowerCase(); pintarGrid(); });
  pintarChips(); pintarGrid(); pintarBarra();
};
function pintarChips() {
  const el = $('#chips'); if (!el) return;
  el.innerHTML = '<button class="chip ' + (S.cat == null ? 'on' : '') + '" data-a="cat" data-id="">Todas</button>' +
    S.categorias.map((c) => '<button class="chip ' + (S.cat === c.id ? 'on' : '') + '" data-a="cat" data-id="' + esc(c.id) + '">' + esc(c.nombre) + '</button>').join('');
}
function pintarGrid() {
  const el = $('#grid'); if (!el) return;
  const l = S.productos.filter((p) => (S.cat == null || p.categoria_id === S.cat) && (!S.q || (p.nombre || '').toLowerCase().includes(S.q)));
  el.innerHTML = l.length ? '<div class="pgrid">' + l.map((p) => {
    const q = enCarrito(p.id);
    return '<button class="prod" data-a="add" data-id="' + esc(p.id) + '" ' + (p.stock <= 0 ? 'disabled' : '') + '>' + (q ? '<span class="q">' + q + '</span>' : '') +
      '<span class="n">' + esc(p.nombre) + '</span><span class="pr"><span class="p">' + money(p.precio) + '</span><span class="st ' + (p.stock <= 0 ? 'out' : p.stock <= (p.stock_minimo == null ? 5 : p.stock_minimo) ? 'low' : '') + '">' + (p.stock <= 0 ? 'Agotado' : 'Stock ' + p.stock) + '</span></span></button>';
  }).join('') + '</div>' : '<div class="empty">No hay productos para mostrar</div>';
}
function pintarBarra() {
  const el = $('#cartbar'); if (!el) return;
  const n = cuentaCarrito();
  el.innerHTML = n ? '<div class="cartbar glass"><div><b>' + n + (n === 1 ? ' producto' : ' productos') + '</b><div class="muted small">' + money(totalCarrito()) + '</div></div><button class="btn" data-a="carrito">Ver carrito</button></div>' : '';
}
H.cat = (el) => { S.cat = el.dataset.id || null; pintarChips(); pintarGrid(); };
H.add = (el) => {
  const p = S.productos.find((x) => x.id === el.dataset.id); if (!p) return;
  const l = S.cart.find((x) => x.id === p.id);
  if (l) { if (l.qty >= p.stock) { toast('No hay más stock de ' + p.nombre, 'err'); return; } l.qty++; }
  else S.cart.push({ id: p.id, nombre: p.nombre, precio: Number(p.precio), stock: p.stock, qty: 1 });
  pintarGrid(); pintarBarra();
};

function pintarCarrito() {
  const m = $('.modal-back .modal'); if (!m) return;
  if (!S.cart.length) { closeModal(); pintarGrid(); pintarBarra(); return; }
  m.innerHTML = '<h3>Resumen de la venta</h3><div class="list">' + S.cart.map((l) =>
    '<div><div><b>' + esc(l.nombre) + '</b><div class="muted small">' + money(l.precio) + ' c/u</div></div><div class="row" style="flex-wrap:nowrap">' +
    '<button class="btn ghost sm" data-a="menos" data-id="' + esc(l.id) + '">−</button><b>' + l.qty + '</b><button class="btn ghost sm" data-a="mas" data-id="' + esc(l.id) + '">+</button>' +
    '<b style="min-width:72px;text-align:right">' + money(l.precio * l.qty) + '</b></div></div>').join('') + '</div>' +
    '<label class="f">Método de pago</label><div class="chips">' + C.metodos.map((x) => '<button class="chip ' + (S.metodo === x ? 'on' : '') + '" data-a="metodo" data-m="' + x + '">' + cap(x) + '</button>').join('') + '</div>' +
    '<label class="f">Cliente (opcional)</label><input class="inp" id="cliente" maxlength="80" value="' + esc(S.cliente || '') + '">' +
    '<div class="row between" style="margin-top:16px"><span class="muted">Total</span><b style="font-size:24px">' + money(totalCarrito()) + '</b></div>' +
    '<div class="row end"><button class="btn ghost" data-a="cerrar-carrito">Seguir vendiendo</button><button class="btn" data-a="confirmar">Confirmar venta</button></div>';
  const c = $('#cliente'); if (c) c.addEventListener('input', () => { S.cliente = c.value; });
}
H.carrito = () => { modal(''); pintarCarrito(); };
H['cerrar-carrito'] = () => { closeModal(); pintarGrid(); pintarBarra(); };
H.mas = (el) => { const l = S.cart.find((x) => x.id === el.dataset.id); if (l && l.qty < l.stock) l.qty++; else toast('No hay más stock', 'err'); pintarCarrito(); };
H.menos = (el) => { const l = S.cart.find((x) => x.id === el.dataset.id); if (l && --l.qty <= 0) S.cart = S.cart.filter((x) => x !== l); pintarCarrito(); };
H.metodo = (el) => { S.metodo = el.dataset.m; pintarCarrito(); };
H.confirmar = async (el) => {
  if (!S.cart.length) return;
  el.disabled = true; el.textContent = 'Registrando…';
  const body = { p_items: S.cart.map((l) => ({ producto_id: l.id, cantidad: l.qty })), p_metodo: S.metodo };
  if ((S.cliente || '').trim()) body.p_cliente = S.cliente.trim();
  try { await api('rest/v1/rpc/registrar_venta', { method: 'POST', body }); }
  catch (e) { el.disabled = false; el.textContent = 'Confirmar venta'; throw e; }
  const t = totalCarrito(); S.cart = []; S.cliente = ''; closeModal();
  toast('Venta registrada · ' + money(t), 'ok');
  await cargarCatalogo(); pintarGrid(); pintarBarra();
};

/* ---------- Inventario ---------- */
let invCat = '', invQ = '';
VISTAS.inventario = async (v, vivo) => {
  await cargarCatalogo(); if (!vivo()) return;
  const catOpts = '<option value="">Todas las categorías</option>' + S.categorias.map((c) => '<option value="' + esc(c.id) + '">' + esc(c.nombre) + '</option>').join('');
  v.innerHTML = '<div class="toolbar"><input class="inp" id="iq" placeholder="Buscar…" value="' + esc(invQ) + '" autocomplete="off"><select class="inp" id="ic" style="max-width:220px">' + catOpts + '</select>' +
    (esAdmin() ? '<button class="btn" data-a="nuevo-prod">+ Producto</button><button class="btn ghost" data-a="cats">Categorías</button>' : '') + '</div><div id="lista"></div>';
  $('#ic').value = invCat;
  $('#iq').addEventListener('input', (e) => { invQ = e.target.value.trim().toLowerCase(); pintarInv(); });
  $('#ic').addEventListener('change', (e) => { invCat = e.target.value; pintarInv(); });
  pintarInv();
};
function pintarInv() {
  const el = $('#lista'); if (!el) return;
  const cats = Object.fromEntries(S.categorias.map((c) => [c.id, c.nombre]));
  const l = S.productos.filter((p) => (!invCat || p.categoria_id === invCat) && (!invQ || (p.nombre || '').toLowerCase().includes(invQ)));
  el.innerHTML = l.length ? l.map((p) => {
    const bajo = p.stock <= (p.stock_minimo == null ? 5 : p.stock_minimo);
    return '<div class="item"><div><div class="t">' + esc(p.nombre) + '</div><div class="muted small">' + esc(cats[p.categoria_id] || 'Sin categoría') + ' · ' + money(p.precio) +
      (esAdmin() ? ' · costo ' + money(p.costo) : '') + '</div></div><div class="actions"><span class="badge ' + (p.stock <= 0 ? 'danger' : bajo ? 'warn' : '') + '">Stock ' + p.stock + '</span>' +
      (esAdmin() ? '<button class="btn soft sm" data-a="reponer" data-id="' + esc(p.id) + '">Reponer</button><button class="btn ghost sm" data-a="editar" data-id="' + esc(p.id) + '">Editar</button>' : '') + '</div></div>';
  }).join('') : '<div class="empty">No hay productos</div>';
}

function formProducto(p) {
  const e = !!p; p = p || {};
  return '<h3>' + (e ? 'Editar producto' : 'Nuevo producto') + '</h3><form data-f="producto" data-id="' + esc(p.id || '') + '">' +
    '<label class="f">Nombre</label><input class="inp" name="nombre" required maxlength="100" value="' + esc(p.nombre) + '">' +
    '<label class="f">Categoría</label><select class="inp" name="categoria_id"><option value="">Sin categoría</option>' + S.categorias.map((c) => '<option value="' + esc(c.id) + '" ' + (p.categoria_id === c.id ? 'selected' : '') + '>' + esc(c.nombre) + '</option>').join('') + '</select>' +
    '<div class="grid2"><div><label class="f">Precio de venta</label><input class="inp" name="precio" type="number" step="0.01" min="0" required value="' + (p.precio == null ? '' : p.precio) + '"></div>' +
    '<div><label class="f">Costo</label><input class="inp" name="costo" type="number" step="0.01" min="0" value="' + (p.costo == null ? 0 : p.costo) + '"></div>' +
    '<div><label class="f">Stock</label><input class="inp" name="stock" type="number" step="1" min="0" required value="' + (p.stock == null ? 0 : p.stock) + '"></div>' +
    '<div><label class="f">Stock mínimo</label><input class="inp" name="stock_minimo" type="number" step="1" min="0" value="' + (p.stock_minimo == null ? 5 : p.stock_minimo) + '"></div></div>' +
    '<label class="f">Descripción (opcional)</label><input class="inp" name="descripcion" maxlength="200" value="' + esc(p.descripcion) + '">' +
    '<div class="row between" style="margin-top:16px">' + (e ? '<button type="button" class="btn danger sm" data-a="del-prod" data-id="' + esc(p.id) + '">Eliminar</button>' : '<span></span>') +
    '<span class="row"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn">Guardar</button></span></div></form>';
}
H['nuevo-prod'] = () => modal(formProducto(null));
H.editar = (el) => modal(formProducto(S.productos.find((x) => x.id === el.dataset.id)));
F.producto = async (f) => {
  const d = { nombre: f.nombre.value.trim(), categoria_id: f.categoria_id.value || null, precio: parseFloat(f.precio.value), costo: parseFloat(f.costo.value || 0),
    stock: parseInt(f.stock.value, 10), stock_minimo: parseInt(f.stock_minimo.value || 5, 10), descripcion: f.descripcion.value.trim() || null };
  if (f.dataset.id) await api('rest/v1/productos?id=eq.' + encodeURIComponent(f.dataset.id), { method: 'PATCH', body: d });
  else await api('rest/v1/productos', { method: 'POST', body: Object.assign(d, { activo: true }) });
  closeModal(); toast('Producto guardado', 'ok'); irA('inventario');
};
H['del-prod'] = async (el) => {
  const id = el.dataset.id;
  if (!(await ask('Eliminar producto', 'Si el producto ya tiene ventas se desactivará en vez de borrarse.', { okText: 'Eliminar', danger: true }))) return;
  try { await api('rest/v1/productos?id=eq.' + encodeURIComponent(id), { method: 'DELETE' }); toast('Producto eliminado', 'ok'); }
  catch (e) { await api('rest/v1/productos?id=eq.' + encodeURIComponent(id), { method: 'PATCH', body: { activo: false } }); toast('Tenía ventas: se desactivó', 'ok'); }
  irA('inventario');
};
H.reponer = (el) => {
  const p = S.productos.find((x) => x.id === el.dataset.id);
  modal('<h3>Reponer stock</h3><p class="muted">' + esc(p.nombre) + ' · stock actual ' + p.stock + '</p><form data-f="reponer" data-id="' + esc(p.id) + '">' +
    '<label class="f">Cantidad que ingresa</label><input class="inp" name="cant" type="number" min="1" step="1" required>' +
    '<label class="f">Nota (proveedor, factura…)</label><input class="inp" name="nota" maxlength="120">' +
    '<div class="row end"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn">Reponer</button></div></form>');
};
F.reponer = async (f) => {
  const nuevo = await api('rest/v1/rpc/reponer_stock', { method: 'POST', body: { p_producto: f.dataset.id, p_cantidad: parseInt(f.cant.value, 10), p_nota: f.nota.value.trim() || null } });
  closeModal(); toast('Stock actualizado: ' + nuevo, 'ok'); irA('inventario');
};
H.cats = () => {
  modal('<h3>Categorías</h3><div id="catl" class="list">' + S.categorias.map((c) => '<div><span>' + esc(c.nombre) + '</span><span class="row"><button class="btn ghost sm" data-a="ren-cat" data-id="' + esc(c.id) + '">Renombrar</button><button class="btn danger sm" data-a="del-cat" data-id="' + esc(c.id) + '">Borrar</button></span></div>').join('') + '</div>' +
    '<form data-f="cat" class="row" style="margin-top:14px;flex-wrap:nowrap"><input class="inp" name="nombre" placeholder="Nueva categoría" required maxlength="60"><button class="btn">Añadir</button></form><div class="row end"><button class="btn ghost" data-a="cerrar">Cerrar</button></div>');
};
F.cat = async (f) => { await api('rest/v1/categorias', { method: 'POST', body: { nombre: f.nombre.value.trim() } }); closeModal(); await irA('inventario'); H.cats(); };
H['ren-cat'] = async (el) => {
  const c = S.categorias.find((x) => x.id === el.dataset.id);
  const n = await ask('Renombrar categoría', 'Nuevo nombre para «' + c.nombre + '»', { input: true, placeholder: c.nombre, okText: 'Guardar' });
  if (n) { await api('rest/v1/categorias?id=eq.' + encodeURIComponent(c.id), { method: 'PATCH', body: { nombre: n } }); await irA('inventario'); }
  H.cats();
};
H['del-cat'] = async (el) => {
  const c = S.categorias.find((x) => x.id === el.dataset.id);
  if (await ask('Borrar categoría', '«' + c.nombre + '» se borrará. Los productos quedarán sin categoría.', { okText: 'Borrar', danger: true })) {
    await api('rest/v1/categorias?id=eq.' + encodeURIComponent(c.id), { method: 'DELETE' }); await irA('inventario');
  }
  H.cats();
};

/* ---------- Ventas ---------- */
let ventasPeriodo = 'hoy';
function desdeISO(p) {
  const d = new Date();
  if (p === 'hoy') { d.setHours(0, 0, 0, 0); return d.toISOString(); }
  if (p === '7d') { d.setDate(d.getDate() - 7); return d.toISOString(); }
  if (p === 'mes') { d.setDate(1); d.setHours(0, 0, 0, 0); return d.toISOString(); }
  return null;
}
VISTAS.ventas = async (v, vivo) => {
  const desde = desdeISO(ventasPeriodo);
  const l = await api('rest/v1/ventas?select=*,venta_items(nombre,cantidad,precio_unitario,subtotal),perfiles!vendedor_id(nombre)&order=creado_en.desc&limit=200' + (desde ? '&creado_en=gte.' + encodeURIComponent(desde) : ''));
  if (!vivo()) return;
  const ok = l.filter((x) => x.estado !== 'anulada'), total = ok.reduce((t, x) => t + Number(x.total), 0);
  v.innerHTML = '<div class="toolbar"><select class="inp" id="per" style="max-width:200px"><option value="hoy">Hoy</option><option value="7d">Últimos 7 días</option><option value="mes">Este mes</option><option value="todo">Todo (últimas 200)</option></select>' +
    '<span class="muted">' + ok.length + ' ventas · <b style="color:var(--text)">' + money(total) + '</b></span></div>' +
    (l.length ? l.map((x) => {
      const an = x.estado === 'anulada';
      return '<div class="item venta" style="display:block" data-a="det"><div class="row between"><div><div class="t">' + money(x.total) + (an ? ' <span class="badge danger">ANULADA</span>' : '') + '</div>' +
        '<div class="muted small">' + fmtFecha(x.creado_en) + ' · ' + esc(cap(x.metodo_pago)) + (x.cliente ? ' · ' + esc(x.cliente) : '') + (x.perfiles ? ' · ' + esc(x.perfiles.nombre) : '') + '</div></div></div>' +
        '<div class="det hidden">' + (x.venta_items || []).map((i) => '<div><span>' + i.cantidad + ' × ' + esc(i.nombre) + '</span><span>' + money(i.subtotal) + '</span></div>').join('') +
        (an && x.motivo_anulacion ? '<div class="muted"><span>Motivo: ' + esc(x.motivo_anulacion) + '</span></div>' : '') +
        (esAdmin() && !an ? '<div class="row end"><button class="btn danger sm" data-a="anular" data-id="' + esc(x.id) + '">Anular venta</button></div>' : '') + '</div></div>';
    }).join('') : '<div class="empty">No hay ventas en este periodo</div>');
  $('#per').value = ventasPeriodo; $('#per').addEventListener('change', (e) => { ventasPeriodo = e.target.value; irA('ventas'); });
};
H.det = (el, ev) => { if (ev.target.closest('[data-a="anular"]')) return; el.querySelector('.det').classList.toggle('hidden'); };
H.anular = async (el, ev) => {
  ev.stopPropagation();
  const m = await ask('Anular venta', 'Se devolverá el stock de los productos. Escribe el motivo:', { input: true, placeholder: 'Ej. error de cobro', okText: 'Anular', danger: true });
  if (m === null) return;
  await api('rest/v1/rpc/anular_venta', { method: 'POST', body: { p_venta: el.dataset.id, p_motivo: m || null } });
  toast('Venta anulada', 'ok'); irA('ventas');
};

/* ---------- Gastos (admin) ---------- */
VISTAS.gastos = async (v, vivo) => {
  if (!esAdmin()) throw new Error('Solo el administrador puede ver los gastos');
  const l = await api('rest/v1/gastos?select=*&order=fecha.desc,creado_en.desc&limit=1000'); if (!vivo()) return;
  const mes = hoyISO().slice(0, 7), totMes = l.filter((g) => (g.fecha || '').startsWith(mes)).reduce((t, g) => t + Number(g.monto), 0);
  v.innerHTML = '<div class="card"><h3>Registrar gasto</h3><form data-f="gasto"><div class="grid2"><div><label class="f">Descripción</label><input class="inp" name="descripcion" required maxlength="100"></div>' +
    '<div><label class="f">Monto</label><input class="inp" name="monto" type="number" step="0.01" min="0.01" required></div>' +
    '<div><label class="f">Categoría (opcional)</label><input class="inp" name="categoria" maxlength="40" placeholder="Alquiler, servicios…"></div>' +
    '<div><label class="f">Fecha</label><input class="inp" name="fecha" type="date" required value="' + hoyISO() + '"></div></div><div class="row end"><button class="btn">Guardar gasto</button></div></form></div>' +
    '<p class="muted" style="margin:14px 2px 8px">Gastos del mes: <b style="color:var(--text)">' + money(totMes) + '</b></p>' +
    (l.length ? l.map((g) => '<div class="item"><div><div class="t">' + esc(g.descripcion) + '</div><div class="muted small">' + esc(g.fecha) + (g.categoria ? ' · ' + esc(g.categoria) : '') + '</div></div>' +
      '<div class="actions"><b>' + money(g.monto) + '</b><button class="btn ghost sm" data-a="del-gasto" data-id="' + esc(g.id) + '">Borrar</button></div></div>').join('') : '<div class="empty">Aún no hay gastos</div>');
};
F.gasto = async (f) => {
  await api('rest/v1/gastos', { method: 'POST', body: { descripcion: f.descripcion.value.trim(), monto: parseFloat(f.monto.value), categoria: f.categoria.value.trim() || null, fecha: f.fecha.value } });
  toast('Gasto guardado', 'ok'); irA('gastos');
};
H['del-gasto'] = async (el) => {
  if (await ask('Borrar gasto', '¿Seguro? No se puede deshacer.', { okText: 'Borrar', danger: true })) { await api('rest/v1/gastos?id=eq.' + encodeURIComponent(el.dataset.id), { method: 'DELETE' }); irA('gastos'); }
};

/* ---------- Historial de inventario (admin) ---------- */
let histTipo = '';
VISTAS.historial = async (v, vivo) => {
  if (!esAdmin()) throw new Error('Solo el administrador puede ver el historial');
  const l = await api('rest/v1/movimientos_inventario?select=*,perfiles(nombre)&order=creado_en.desc&limit=300' + (histTipo ? '&tipo=eq.' + histTipo : '')); if (!vivo()) return;
  const tipos = ['', 'venta', 'ingreso', 'ajuste', 'creacion', 'anulacion', 'precio'];
  v.innerHTML = '<div class="chips">' + tipos.map((t) => '<button class="chip ' + (histTipo === t ? 'on' : '') + '" data-a="htipo" data-t="' + t + '">' + (t ? cap(t) : 'Todos') + '</button>').join('') + '</div>' +
    (l.length ? l.map((m) => '<div class="item"><div><div class="t">' + esc(m.producto_nombre) + ' <span class="badge">' + esc(m.tipo) + '</span></div>' +
      '<div class="muted small">' + fmtFecha(m.creado_en) + (m.perfiles ? ' · ' + esc(m.perfiles.nombre) : '') + (m.nota ? ' · ' + esc(m.nota) : '') + '</div></div>' +
      '<div class="right small">' + (m.stock_anterior != null ? 'Stock ' + m.stock_anterior + ' → <b>' + m.stock_nuevo + '</b>' : '') +
      (m.precio_anterior != null || m.precio_nuevo != null ? '<br>Precio ' + money(m.precio_anterior) + ' → <b>' + money(m.precio_nuevo) + '</b>' : '') + '</div></div>').join('') : '<div class="empty">Sin movimientos</div>');
};
H.htipo = (el) => { histTipo = el.dataset.t; irA('historial'); };

/* ---------- Equipo (admin) ---------- */
VISTAS.equipo = async (v, vivo) => {
  if (!esAdmin()) throw new Error('Solo el administrador puede gestionar el equipo');
  const nid = S.est.negocio.id;
  const [l, n] = await Promise.all([
    api('rest/v1/perfiles?select=*&negocio_id=eq.' + encodeURIComponent(nid) + '&order=creado_en.asc'),
    api('rest/v1/rpc/mi_estado', { method: 'POST', body: {} }),
  ]); if (!vivo()) return;
  S.est = n; const cod = n.negocio.codigo;
  const pend = l.filter((p) => p.pendiente), eq = l.filter((p) => !p.pendiente);
  v.innerHTML = '<div class="card"><h3>Código de tu negocio</h3><p class="muted small">Compártelo con tus vendedores. Al registrarse, escriben este código y tú los apruebas aquí. Solo entrarán a la información de <b>' + esc(n.negocio.nombre) + '</b>.</p>' +
    '<div class="codebox"><code id="cod">' + esc(cod) + '</code><button class="btn soft sm" data-a="copiar" data-v="' + esc(cod) + '">Copiar</button><button class="btn ghost sm" data-a="regen">Generar otro</button></div></div>' +
    (pend.length ? '<h3 style="margin:16px 2px 8px">Solicitudes pendientes</h3>' + pend.map((p) => '<div class="item"><div><div class="t">' + esc(cap(p.nombre)) + '</div><div class="muted small">' + esc(p.email || '') + '</div></div><div class="actions">' +
      '<button class="btn sm" data-a="miembro" data-acc="aprobar" data-id="' + esc(p.id) + '">Aprobar</button><button class="btn ghost sm" data-a="miembro" data-acc="rechazar" data-id="' + esc(p.id) + '">Rechazar</button></div></div>').join('') : '') +
    '<h3 style="margin:16px 2px 8px">Equipo (' + eq.length + ')</h3>' + eq.map((p) => {
      const yo = p.id === S.est.id;
      return '<div class="item"><div><div class="t">' + esc(cap(p.nombre)) + (yo ? ' (tú)' : '') + '</div><div class="muted small">' + esc(p.email || '') + '</div></div><div class="actions">' +
        '<button class="btn soft sm" ' + (yo || p.es_superadmin ? 'disabled' : '') + ' data-a="miembro" data-acc="' + (p.rol === 'administrador' ? 'vendedor' : 'admin') + '" data-id="' + esc(p.id) + '" title="Cambiar rol">' + (p.rol === 'administrador' ? 'Administrador' : 'Vendedor') + '</button>' +
        '<label class="sw" title="Activo"><input type="checkbox" ' + (p.activo !== false ? 'checked' : '') + ' ' + (yo || p.es_superadmin ? 'disabled' : '') + ' data-a="miembro-activo" data-id="' + esc(p.id) + '"><span></span></label>' +
        (yo ? '' : '<button class="btn ghost sm" data-a="miembro" data-acc="quitar" data-id="' + esc(p.id) + '">Quitar</button>') + '</div></div>';
    }).join('');
};
async function rpcMiembro(id, acc) { await api('rest/v1/rpc/gestionar_miembro', { method: 'POST', body: { p_id: id, p_accion: acc } }); }
H.miembro = async (el) => {
  const acc = el.dataset.acc;
  if ((acc === 'quitar' || acc === 'rechazar') && !(await ask(acc === 'quitar' ? 'Quitar del negocio' : 'Rechazar solicitud', 'Esta persona perderá el acceso a tu negocio.', { okText: 'Confirmar', danger: true }))) return;
  if (acc === 'admin' && !(await ask('Dar rol de administrador', 'Tendrá control total de tu negocio y deberá activar la verificación en dos pasos.', { okText: 'Confirmar' }))) return;
  await rpcMiembro(el.dataset.id, acc); toast('Listo', 'ok'); irA('equipo');
};
H['miembro-activo'] = async (el) => { try { await rpcMiembro(el.dataset.id, el.checked ? 'activar' : 'desactivar'); } finally { irA('equipo'); } };
H.copiar = async (el) => { try { await navigator.clipboard.writeText(el.dataset.v); toast('Código copiado', 'ok'); } catch (e) { toast('Selecciona y copia el código manualmente', 'err'); } };
H.regen = async () => {
  if (!(await ask('Generar otro código', 'El código anterior dejará de funcionar. Tus vendedores actuales no se ven afectados.', { okText: 'Generar' }))) return;
  await api('rest/v1/rpc/regenerar_codigo', { method: 'POST', body: {} }); toast('Código nuevo generado', 'ok'); irA('equipo');
};

/* ---------- Exportar a Excel y copia de seguridad (admin) ---------- */
H.exportar = () => {
  const it = (a, t) => '<button class="item" style="width:100%;font:inherit;color:inherit;cursor:pointer;text-align:left" data-a="' + a + '"><span class="t">' + t + '</span></button>';
  modal('<h3>Exportar a Excel</h3><p class="muted small">Se descarga un archivo CSV que abre Excel o Google Sheets.</p>' +
    it('exp-ventas', 'Ventas (con detalle y ganancia)') + it('exp-inv', 'Inventario') + it('exp-gastos', 'Gastos') + it('exp-hist', 'Historial de inventario'));
};
H['exp-ventas'] = async () => {
  toast('Preparando archivo…');
  const l = await api('rest/v1/ventas?select=*,venta_items(nombre,cantidad,precio_unitario,costo_unitario,subtotal),perfiles!vendedor_id(nombre)&order=creado_en.desc&limit=5000');
  const f = [['Fecha', 'Vendedor', 'Cliente', 'Método de pago', 'Estado', 'Producto', 'Cantidad', 'Precio unit.', 'Costo unit.', 'Subtotal', 'Ganancia', 'Total venta']];
  l.forEach((v) => (v.venta_items || []).forEach((i) => {
    const ok = v.estado !== 'anulada', q = i.cantidad || 0, pu = Number(i.precio_unitario || 0), cu = Number(i.costo_unitario || 0);
    f.push([fmtFecha(v.creado_en), v.perfiles ? v.perfiles.nombre : '', v.cliente, v.metodo_pago, ok ? 'completada' : 'anulada', i.nombre, q, num(pu), num(cu), num(pu * q), ok ? num((pu - cu) * q) : '0.00', num(v.total)]);
  }));
  if (f.length < 2) return toast('No hay datos para exportar', 'err');
  closeModal(); bajarCsv('ventas', f);
};
H['exp-inv'] = async () => {
  toast('Preparando archivo…');
  await cargarCatalogo(); const cats = Object.fromEntries(S.categorias.map((c) => [c.id, c.nombre]));
  const f = [['Producto', 'Categoría', 'Precio', 'Costo', 'Margen unit.', 'Stock', 'Stock mínimo', 'Valor en venta', 'Valor al costo']];
  S.productos.forEach((p) => f.push([p.nombre, cats[p.categoria_id] || '', num(p.precio), num(p.costo), num(p.precio - p.costo), p.stock, p.stock_minimo, num(p.precio * p.stock), num(p.costo * p.stock)]));
  closeModal(); bajarCsv('inventario', f);
};
H['exp-gastos'] = async () => {
  const l = await api('rest/v1/gastos?select=*&order=fecha.desc&limit=5000');
  if (!l.length) return toast('No hay datos para exportar', 'err');
  closeModal(); bajarCsv('gastos', [['Fecha', 'Descripción', 'Categoría', 'Monto']].concat(l.map((g) => [g.fecha, g.descripcion, g.categoria, num(g.monto)])));
};
H['exp-hist'] = async () => {
  const l = await api('rest/v1/movimientos_inventario?select=*,perfiles(nombre)&order=creado_en.desc&limit=5000');
  if (!l.length) return toast('No hay datos para exportar', 'err');
  closeModal(); bajarCsv('historial_inventario', [['Fecha', 'Producto', 'Tipo', 'Cantidad', 'Stock anterior', 'Stock nuevo', 'Precio anterior', 'Precio nuevo', 'Usuario', 'Nota']]
    .concat(l.map((m) => [fmtFecha(m.creado_en), m.producto_nombre, m.tipo, m.cantidad, m.stock_anterior, m.stock_nuevo, num(m.precio_anterior), num(m.precio_nuevo), m.perfiles ? m.perfiles.nombre : '', m.nota])));
};

const TABLAS_BACKUP = [
  ['categorias', 'rest/v1/categorias?select=*&order=nombre.asc&limit=10000'],
  ['productos', 'rest/v1/productos?select=*&order=nombre.asc&limit=10000'],
  ['ventas', 'rest/v1/ventas?select=*,venta_items(*)&order=creado_en.desc&limit=100000'],
  ['gastos', 'rest/v1/gastos?select=*&order=fecha.desc&limit=100000'],
  ['movimientos_inventario', 'rest/v1/movimientos_inventario?select=*&order=creado_en.desc&limit=100000'],
  ['perfiles', () => 'rest/v1/perfiles?select=id,nombre,email,rol,activo,creado_en&negocio_id=eq.' + encodeURIComponent(S.est.negocio.id)],
];
H.backup = () => modal('<h3>Copia de seguridad</h3><p class="muted">Se descargará un archivo con todo tu negocio: productos, categorías, ventas con detalle, gastos, historial de inventario y equipo. Guárdalo en un lugar seguro y hazlo con frecuencia.</p>' +
  '<div class="row end"><button class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn" data-a="hacer-backup">Crear copia</button></div>');
H['hacer-backup'] = async (el) => {
  el.disabled = true;
  const datos = { app: 'NEXO', version_copia: 1, fecha: new Date().toISOString() };
  try {
    for (let i = 0; i < TABLAS_BACKUP.length; i++) {
      el.textContent = 'Descargando ' + (i + 1) + '/' + TABLAS_BACKUP.length + '…';
      const u = TABLAS_BACKUP[i][1];
      datos[TABLAS_BACKUP[i][0]] = await api(typeof u === 'function' ? u() : u);
    }
  } catch (e) { el.disabled = false; el.textContent = 'Crear copia'; throw e; }
  bajar('NEXO_copia_' + stamp() + '.json', 'application/json', JSON.stringify(datos, null, 2));
  closeModal(); toast('Copia creada y descargada', 'ok');
};

/* ---------- pantallas de acceso: 2FA, negocio, espera ---------- */
function pantalla(titulo, sub, cuerpo, pie = true) {
  $('#app').innerHTML = '<div class="auth"><div class="box glass"><div class="brand">' + logoHtml() + '<div><h2>' + esc(titulo) + '</h2><div class="muted small">' + esc(sub) + '</div></div></div>' + cuerpo +
    (pie ? '<p class="right" style="margin:14px 0 0"><button class="lnk" data-a="salir-directo">Cerrar sesión</button></p>' : '') + '</div></div>';
}
H['salir-directo'] = () => salir();
H.reintentar = () => entrar();
H['reintentar-mfa'] = () => renderMfa();

function qrSrc(q) {
  if (!q) return '';
  let svg = q; if (q.startsWith('data:')) svg = q.slice(q.indexOf(',') + 1);
  try { svg = decodeURIComponent(svg); } catch (e) { /* ya venía sin codificar */ }
  if (svg.indexOf('<svg') < 0) return '';
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
}
function formCodigo(fid, intro) {
  return intro + '<form data-f="mfa" data-fid="' + esc(fid) + '"><input class="inp otp" name="code" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="one-time-code" required placeholder="000000" aria-label="Código de 6 dígitos">' +
    '<button class="btn block" style="margin-top:14px">Verificar</button></form>';
}
async function renderMfa() {
  const sub = 'Verificación en dos pasos';
  pantalla('Seguridad', sub, loading());
  try {
    const u = await api('auth/v1/user');
    const fs = (u.factors || []).filter((f) => f.factor_type === 'totp');
    const ok = fs.find((f) => f.status === 'verified');
    if (ok) { pantalla('Verifica tu identidad', sub, formCodigo(ok.id, '<p class="muted">Abre tu app <b>Authenticator</b> y escribe el código de 6 dígitos de NEXO.</p>')); return; }
    for (const f of fs) { try { await api('auth/v1/factors/' + f.id, { method: 'DELETE' }); } catch (e) { /* ignora */ } }
    const r = await api('auth/v1/factors', { method: 'POST', body: { factor_type: 'totp', friendly_name: 'NEXO ' + Date.now().toString(36), issuer: 'NEXO' } });
    const t = r.totp || {}, src = qrSrc(t.qr_code);
    const intro = '<p class="muted small">Los administradores deben proteger su cuenta con un segundo paso. Solo se configura una vez.</p>' +
      '<ol class="steps"><li>Instala <b>Google Authenticator</b>, Microsoft Authenticator o Authy en tu celular.</li><li>Escanea el código QR (o escribe la clave).</li><li>Escribe abajo el código de 6 dígitos que muestra la app.</li></ol>' +
      (src ? '<div class="qr"><img alt="Código QR para tu app Authenticator" src="' + esc(src) + '"></div>' : '') +
      '<p class="small muted" style="text-align:center;margin:8px 0 4px">Clave manual</p><div class="codebox"><code>' + esc(t.secret || '') + '</code><button class="btn soft sm" data-a="copiar" data-v="' + esc(t.secret || '') + '">Copiar</button></div>' +
      (t.uri && t.uri.startsWith('otpauth://') ? '<p class="small" style="text-align:center"><a class="lnk" href="' + esc(t.uri) + '">Abrir en mi app Authenticator (celular)</a></p>' : '');
    pantalla('Activa tu verificación', sub, formCodigo(r.id, intro));
  } catch (e) {
    pantalla('Seguridad', sub, '<p class="muted">' + esc(e.message) + '</p><button class="btn block" data-a="reintentar-mfa">Reintentar</button>');
  }
}
F.mfa = async (f) => {
  const fid = f.dataset.fid;
  const ch = await api('auth/v1/factors/' + encodeURIComponent(fid) + '/challenge', { method: 'POST', body: {} });
  const j = await api('auth/v1/factors/' + encodeURIComponent(fid) + '/verify', { method: 'POST', body: { challenge_id: ch.id, code: f.code.value.trim() } });
  saveSes({ access: j.access_token, refresh: j.refresh_token, uid: (ses && ses.uid) || (j.user && j.user.id) });
  await entrar();
};

function rubroCampos(actual) {
  const custom = actual && !RUBROS.includes(actual), sel = custom ? 'Otro' : (actual || RUBROS[0]);
  return '<label class="f">Rubro del negocio</label><select class="inp" name="rubro" data-a="rubro-sel">' + RUBROS.map((r) => '<option ' + (r === sel ? 'selected' : '') + '>' + esc(r) + '</option>').join('') + '</select>' +
    '<input class="inp ' + (sel === 'Otro' ? '' : 'hidden') + '" name="rubro_otro" placeholder="¿Cuál es tu rubro?" maxlength="40" style="margin-top:8px" value="' + esc(custom ? actual : '') + '">';
}
H['rubro-sel'] = (el) => { const o = el.form.rubro_otro; o.classList.toggle('hidden', el.value !== 'Otro'); if (el.value === 'Otro') o.focus(); };
const leerRubro = (f) => (f.rubro.value === 'Otro' ? f.rubro_otro.value.trim() : f.rubro.value);

function renderOnboarding() {
  pantalla('Bienvenido a NEXO', 'Elige cómo empezar',
    '<h3>Crear mi negocio</h3><p class="muted small">Serás el administrador. El equipo de NEXO revisa y aprueba cada negocio antes de activarlo.</p>' +
    '<form data-f="negocio"><label class="f">Nombre del negocio</label><input class="inp" name="nombre" required minlength="2" maxlength="80">' + rubroCampos('') +
    '<button class="btn block" style="margin-top:14px">Crear negocio</button></form>' +
    '<div class="or"><span>o</span></div>' +
    '<h3>Unirme a un negocio</h3><p class="muted small">Pide el código al administrador de tu negocio. Él debe aprobar tu ingreso.</p>' +
    '<form data-f="unirse"><input class="inp" name="codigo" required maxlength="20" placeholder="Código del negocio" autocapitalize="characters" autocomplete="off"><button class="btn soft block" style="margin-top:12px">Enviar solicitud</button></form>');
}
F.negocio = async (f) => {
  const rubro = leerRubro(f);
  if (rubro.length < 2) throw new Error('Indica el rubro de tu negocio');
  await api('rest/v1/rpc/crear_negocio', { method: 'POST', body: { p_nombre: f.nombre.value.trim(), p_rubro: rubro } });
  toast('Negocio creado. Ahora activa tu verificación en dos pasos.', 'ok'); await entrar();
};
F.unirse = async (f) => {
  await api('rest/v1/rpc/unirse_negocio', { method: 'POST', body: { p_codigo: f.codigo.value.trim() } });
  toast('Solicitud enviada', 'ok'); await entrar();
};
function renderEspera(tipo) {
  const n = S.est.negocio || {};
  let t, m, nota = n.nota ? '<p class="muted small">Motivo: ' + esc(n.nota) + '</p>' : '';
  if (tipo === 'miembro') { t = 'Esperando aprobación'; m = 'Tu solicitud para unirte a «' + n.nombre + '» está pendiente. El administrador de ese negocio debe aprobarte.'; nota = ''; }
  else if (n.estado === 'rechazado') { t = 'Negocio no aprobado'; m = 'Tu negocio «' + n.nombre + '» no fue aprobado por ahora.'; }
  else if (n.estado === 'suspendido') { t = 'Negocio suspendido'; m = 'El acceso de «' + n.nombre + '» está suspendido temporalmente.'; }
  else { t = 'Negocio en revisión'; m = 'Tu negocio «' + n.nombre + '» (' + n.rubro + ') fue enviado. El administrador de NEXO lo revisará; apenas lo apruebe podrás usarlo.'; nota = ''; }
  pantalla(t, n.nombre || '', '<p class="muted">' + esc(m) + '</p>' + nota + '<button class="btn block" data-a="reintentar">Actualizar estado</button>');
}

/* ---------- Mi negocio ---------- */
H['mi-negocio'] = () => {
  const n = S.est.negocio;
  modal('<h3>Mi negocio</h3><form data-f="minegocio"><label class="f">Nombre</label><input class="inp" name="nombre" required minlength="2" maxlength="80" value="' + esc(n.nombre) + '">' + rubroCampos(n.rubro) +
    '<p class="muted small" style="margin-top:12px">Estado: <b>' + esc(n.estado) + '</b></p><div class="row end"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn">Guardar</button></div></form>');
};
F.minegocio = async (f) => {
  const rubro = leerRubro(f); if (rubro.length < 2) throw new Error('Indica el rubro');
  await api('rest/v1/rpc/actualizar_negocio', { method: 'POST', body: { p_nombre: f.nombre.value.trim(), p_rubro: rubro } });
  await cargarEstado(); closeModal(); renderShell(); toast('Negocio actualizado', 'ok');
};

/* ---------- Caja ---------- */
VISTAS.caja = async (v, vivo) => {
  const [c, h] = await Promise.all([
    api('rest/v1/rpc/resumen_caja', { method: 'POST', body: {} }),
    api('rest/v1/cajas?select=*,perfiles(nombre)&estado=eq.cerrada&order=cerrada_en.desc&limit=30'),
  ]); if (!vivo()) return;
  S.caja = c;
  const kpi = (l, val, s) => '<div class="card kpi"><div class="l">' + l + '</div><div class="v">' + val + '</div><div class="s">' + s + '</div></div>';
  const dif = (d) => { d = Number(d || 0); return d === 0 ? '<span class="badge">Cuadra</span>' : d < 0 ? '<span class="badge danger">Faltan ' + money(-d) + '</span>' : '<span class="badge warn">Sobran ' + money(d) + '</span>'; };
  v.innerHTML = (c ?
    '<div class="card"><div class="row between"><h3>Caja abierta</h3><span class="badge">desde ' + esc(fmtFecha(c.abierta_en)) + '</span></div><div class="kpis" style="margin-top:8px">' +
      kpi('Monto inicial', money(c.monto_inicial), 'efectivo de apertura') + kpi('Ventas del turno', money(c.total_ventas), c.n_ventas + (c.n_ventas === 1 ? ' venta' : ' ventas')) +
      kpi('Efectivo esperado', money(c.efectivo_esperado), 'inicial + ventas en efectivo') + '</div>' +
      '<div class="row end"><button class="btn danger" data-a="cerrar-caja">Cerrar caja</button></div></div>' :
    '<div class="card"><h3>Abrir caja</h3><p class="muted small">Indica con cuánto efectivo empiezas. Necesitas la caja abierta para registrar ventas.</p>' +
      '<form data-f="abrircaja"><div class="grid2"><div><label class="f">Monto inicial (efectivo)</label><input class="inp" name="monto" type="number" step="0.01" min="0" required value="0"></div>' +
      '<div><label class="f">Nota (opcional)</label><input class="inp" name="nota" maxlength="80"></div></div><div class="row end"><button class="btn">Abrir caja</button></div></form></div>') +
    '<h3 style="margin:18px 2px 8px">Cierres anteriores</h3>' +
    (h.length ? h.map((x) => '<div class="item"><div><div class="t">' + money(x.total_ventas) + ' <span class="muted small">· ' + (x.n_ventas || 0) + ' ventas</span></div><div class="muted small">' + esc(fmtFecha(x.cerrada_en)) + (x.perfiles ? ' · ' + esc(x.perfiles.nombre) : '') + '</div></div><div class="right small">Contado ' + money(x.monto_contado) + '<br>' + dif(x.diferencia) + '</div></div>').join('') : '<div class="empty">Aún no hay cierres de caja</div>');
};
F.abrircaja = async (f) => {
  await api('rest/v1/rpc/abrir_caja', { method: 'POST', body: { p_monto: parseFloat(f.monto.value || 0), p_nota: f.nota.value.trim() || null } });
  toast('Caja abierta', 'ok'); irA('caja');
};
H['cerrar-caja'] = () => {
  modal('<h3>Cerrar caja</h3><p class="muted">Efectivo esperado en caja: <b style="color:var(--text)">' + money(S.caja && S.caja.efectivo_esperado) + '</b></p>' +
    '<form data-f="cerrarcaja"><label class="f">Efectivo contado</label><input class="inp" name="contado" type="number" step="0.01" min="0" required>' +
    '<label class="f">Nota (opcional)</label><input class="inp" name="nota" maxlength="120"><div class="row end"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn danger">Cerrar caja</button></div></form>');
};
F.cerrarcaja = async (f) => {
  const r = await api('rest/v1/rpc/cerrar_caja', { method: 'POST', body: { p_contado: parseFloat(f.contado.value), p_nota: f.nota.value.trim() || null } });
  const d = Number(r.diferencia || 0);
  modal('<h3>Caja cerrada</h3><div class="list"><div><span>Ventas</span><b>' + r.n_ventas + ' · ' + money(r.total_ventas) + '</b></div><div><span>Esperado</span><b>' + money(r.efectivo_esperado) + '</b></div><div><span>Contado</span><b>' + money(r.monto_contado) + '</b></div>' +
    '<div><span>Diferencia</span><b style="color:' + (d === 0 ? 'var(--primary)' : d < 0 ? 'var(--danger)' : 'var(--warn)') + '">' + (d === 0 ? 'Cuadra' : (d < 0 ? 'Faltan ' : 'Sobran ') + money(Math.abs(d))) + '</b></div></div><div class="row end"><button class="btn" data-a="cerrar">Listo</button></div>');
  irA('caja');
};

/* ---------- Novedades y avisos ---------- */
const vistoTs = () => new Date(LS.getItem('nexo_visto') || 0);
const sinLeer = () => (S.anun || []).filter((a) => new Date(a.creado_en) > vistoTs()).length;
function pintarCampana() {
  const d = $('#bdot'); if (!d) return;
  const n = sinLeer(); d.textContent = n > 9 ? '9+' : String(n); d.classList.toggle('hidden', !n);
}
async function cargarAnuncios() {
  try { S.anun = await api('rest/v1/anuncios?select=*&activo=eq.true&order=creado_en.desc&limit=30'); } catch (e) { S.anun = []; }
  pintarCampana();
  const n = sinLeer(); if (n) toast('Tienes ' + n + (n === 1 ? ' novedad nueva' : ' novedades nuevas'));
}
H.novedades = () => {
  const l = S.anun || [], nuevo = (a) => new Date(a.creado_en) > vistoTs();
  const hayAct = l.some((a) => a.tipo === 'actualizacion');
  modal('<h3>Novedades y avisos</h3>' + (l.length ? l.map((a) => '<div class="item" style="display:block"><div class="row between"><span class="badge ' + (a.tipo === 'mantenimiento' ? 'warn' : '') + '">' + esc(TIPOS_ANUNCIO[a.tipo] || a.tipo) + '</span><span class="muted small">' + esc(fmtFecha(a.creado_en)) + (nuevo(a) ? ' · <b style="color:var(--primary)">nuevo</b>' : '') + '</span></div>' +
    '<div class="t" style="margin-top:6px">' + esc(a.titulo) + '</div><div class="muted" style="white-space:pre-wrap">' + esc(a.mensaje) + '</div></div>').join('') : '<div class="empty">No hay novedades por ahora</div>') +
    '<div class="row end">' + (hayAct ? '<a class="btn soft" data-apk href="' + esc(apkUrl()) + '" download>Descargar app</a>' : '') + '<button class="btn" data-a="cerrar">Cerrar</button></div>', true);
  if (l.length) { LS.setItem('nexo_visto', l[0].creado_en); pintarCampana(); }
};

/* ---------- Plataforma (solo administrador de NEXO) ---------- */
const rpc = (n, body) => api('rest/v1/rpc/' + n, { method: 'POST', body: body || {} });
const estBadge = (e) => '<span class="badge ' + (e === 'pendiente' ? 'warn' : e === 'aprobado' ? '' : 'danger') + '">' + esc(cap(e)) + '</span>';

const barrasH = (items, color) => {
  const max = Math.max(1, ...items.map((x) => x.n));
  return items.length ? '<div class="hbars">' + items.map((x) => '<div class="hb"><span class="hl">' + esc(x.l) + '</span><span class="ht"><i style="width:' + Math.max(3, (x.n / max) * 100) + '%;' + (color ? 'background:' + color : '') + '"></i></span><b>' + x.n + '</b></div>').join('') + '</div>' : '<div class="muted">Sin datos aún</div>';
};
const serieDias = (arr) => (arr || []).map((d) => ({ dia: d.dia, unidades: d.n }));
VISTAS['p-resumen'] = async (v, vivo) => {
  const r = await rpc('admin_resumen_plataforma'); if (!vivo()) return;
  const kpi = (l, val, s, color) => '<div class="card kpi"><div class="l">' + l + '</div><div class="v" ' + (color ? 'style="color:' + color + '"' : '') + '>' + val + '</div><div class="s">' + s + '</div></div>';
  const v14 = serieDias(r.ventas_14d), u14 = serieDias(r.usuarios_14d);
  const sum = (a) => a.reduce((t, d) => t + d.unidades, 0);
  v.innerHTML = '<div class="kpis">' + kpi('Usuarios registrados', r.usuarios, (r.inactivos || 0) + ' con acceso invalidado') +
    kpi('Vendedores', r.vendedores, 'en todas las tiendas') + kpi('Administradores de negocio', r.administradores, 'uno por tienda') +
    kpi('Ventas de hoy', r.ventas_hoy, (r.negocios_activos_hoy || 0) + ' tiendas con ventas hoy') + kpi('Ventas totales', r.ventas_total, 'desde el inicio') +
    kpi('Negocios', r.negocios, r.aprobados + ' aprobados') + kpi('Por aprobar', r.pendientes, 'esperan tu revisión', r.pendientes > 0 ? 'var(--warn)' : '') +
    kpi('Sin negocio', r.sin_negocio, 'usuarios sin tienda') + '</div>' +
    (r.pendientes > 0 ? '<div class="card" style="margin-top:12px"><div class="row between"><div><h3>' + r.pendientes + (r.pendientes === 1 ? ' negocio espera' : ' negocios esperan') + ' aprobación</h3><div class="muted small">Revisa el rubro y el dueño antes de activarlo.</div></div><button class="btn" data-a="rev-pend">Revisar</button></div></div>' : '') +
    '<div class="card" style="margin-top:12px"><h3>Ventas por día · todas las tiendas</h3><div class="muted small">Últimos 14 días · ' + sum(v14) + ' ventas en total</div>' + graficoUnidades(v14, 'venta', 'ventas') + '</div>' +
    '<div class="card" style="margin-top:12px"><h3>Usuarios registrados por día</h3><div class="muted small">Últimos 14 días · ' + sum(u14) + ' nuevos</div>' + graficoUnidades(u14, 'usuario', 'usuarios') + '</div>' +
    '<div class="cgrid" style="margin-top:12px"><div class="card"><h3>Tipos de usuario</h3>' + barrasH([{ l: 'Vendedores', n: r.vendedores }, { l: 'Administradores', n: r.administradores }, { l: 'Sin negocio', n: r.sin_negocio }, { l: 'Acceso invalidado', n: r.inactivos }], '') + '</div>' +
    '<div class="card"><h3>Estado de los negocios</h3>' + barrasH([{ l: 'Aprobados', n: r.aprobados }, { l: 'Pendientes', n: r.pendientes }, { l: 'Suspendidos / rechazados', n: r.suspendidos }], '') + '</div></div>' +
    '<div class="cgrid" style="margin-top:12px"><div class="card"><h3>Negocios por rubro</h3>' + barrasH((r.por_rubro || []).map((x) => ({ l: x.rubro, n: x.n }))) + '</div>' +
    '<div class="card"><h3>Tiendas con más ventas hoy</h3>' + barrasH((r.top_negocios_hoy || []).map((x) => ({ l: x.nombre, n: x.n }))) + '</div></div>' +
    '<p class="muted small" style="margin-top:12px">Solo ves conteos y tendencias generales. Los montos, ganancias e inventario de cada negocio son privados.</p>';
};
let negFiltro = '', negRubro = '', negQ = '';
H['rev-pend'] = () => { negFiltro = 'pendiente'; irA('p-negocios'); };
VISTAS['p-negocios'] = async (v, vivo) => {
  S.negs = await rpc('admin_listar_negocios'); if (!vivo()) return;
  const rubros = [...new Set(S.negs.map((n) => n.rubro))].sort();
  const cnt = (e) => (e ? S.negs.filter((n) => n.estado === e).length : S.negs.length);
  v.innerHTML = '<div class="chips">' + [['', 'Todos'], ['pendiente', 'Pendientes'], ['aprobado', 'Aprobados'], ['rechazado', 'Rechazados'], ['suspendido', 'Suspendidos']].map((c) =>
    '<button class="chip ' + (negFiltro === c[0] ? 'on' : '') + '" data-a="neg-f" data-e="' + c[0] + '">' + c[1] + ' (' + cnt(c[0]) + ')</button>').join('') + '</div>' +
    '<div class="toolbar"><input class="inp" id="nq" placeholder="Buscar negocio o dueño…" value="' + esc(negQ) + '" autocomplete="off"><select class="inp" id="nr" style="max-width:240px"><option value="">Todos los rubros</option>' + rubros.map((r) => '<option>' + esc(r) + '</option>').join('') + '</select></div><div id="nl"></div>';
  $('#nr').value = negRubro;
  $('#nq').addEventListener('input', (e) => { negQ = e.target.value.trim().toLowerCase(); pintarNegs(); });
  $('#nr').addEventListener('change', (e) => { negRubro = e.target.value; pintarNegs(); });
  pintarNegs();
};
H['neg-f'] = (el) => { negFiltro = el.dataset.e; irA('p-negocios'); };
function pintarNegs() {
  const el = $('#nl'); if (!el) return;
  const l = S.negs.filter((n) => (!negFiltro || n.estado === negFiltro) && (!negRubro || n.rubro === negRubro) &&
    (!negQ || (n.nombre + ' ' + (n.duenio || '') + ' ' + (n.email || '')).toLowerCase().includes(negQ)));
  const btn = (n, e, t, cls) => '<button class="btn ' + cls + ' sm" data-a="neg-est" data-id="' + esc(n.id) + '" data-e="' + e + '">' + t + '</button>';
  el.innerHTML = l.length ? l.map((n) => '<div class="item" style="align-items:flex-start"><div><div class="t">' + esc(n.nombre) + ' ' + estBadge(n.estado) + '</div>' +
    '<div class="muted small">' + esc(n.rubro) + ' · ' + esc(n.duenio || '—') + (n.email ? ' (' + esc(n.email) + ')' : '') + '</div>' +
    '<div class="muted small">' + n.usuarios + ' usuarios · ' + n.ventas + ' ventas' + (n.ultima_venta ? ' · última ' + esc(fmtFecha(n.ultima_venta)) : '') + ' · registrado ' + esc(fmtFecha(n.creado_en)) + '</div>' +
    (n.nota_revision ? '<div class="small" style="margin-top:4px">Nota: ' + esc(n.nota_revision) + '</div>' : '') + '</div><div class="actions">' +
    '<button class="btn ghost sm" data-a="neg-det" data-id="' + esc(n.id) + '">Detalle</button>' +
    (n.estado === 'pendiente' ? btn(n, 'aprobado', 'Aprobar', '') + btn(n, 'rechazado', 'Rechazar', 'ghost') : n.estado === 'aprobado' ? btn(n, 'suspendido', 'Suspender', 'ghost') : btn(n, 'aprobado', 'Reactivar', 'soft')) +
    '</div></div>').join('') : '<div class="empty">No hay negocios con ese filtro</div>';
}
H['neg-est'] = async (el) => {
  const e = el.dataset.e; let nota = null;
  if (e === 'rechazado' || e === 'suspendido') { nota = await ask(e === 'rechazado' ? 'Rechazar negocio' : 'Suspender negocio', 'Escribe el motivo (el dueño lo verá):', { input: true, placeholder: 'Motivo (opcional)', okText: 'Confirmar', danger: true }); if (nota === null) return; }
  await rpc('admin_set_estado_negocio', { p_id: el.dataset.id, p_estado: e, p_nota: nota || null });
  toast('Negocio ' + (e === 'aprobado' ? 'aprobado' : e), 'ok'); irA('p-negocios');
};

/* Detalle de un negocio (sin ventas ni dinero) y edición de nombre/rubro/roles */
H['neg-det'] = async (el) => {
  const d = await rpc('admin_detalle_negocio', { p_id: el.dataset.id }); S.det = d;
  modal('<h3>' + esc(d.nombre) + ' ' + estBadge(d.estado) + '</h3><p class="muted small">Registrado ' + esc(fmtFecha(d.creado_en)) + '. Por privacidad no ves ventas ni ganancias.</p>' +
    '<div class="kpis"><div class="card kpi"><div class="l">Productos</div><div class="v">' + d.productos + '</div></div><div class="card kpi"><div class="l">Categorías</div><div class="v">' + d.categorias + '</div></div>' +
    '<div class="card kpi"><div class="l">Ventas</div><div class="v">' + d.ventas + '</div><div class="s">cantidad</div></div><div class="card kpi"><div class="l">Cajas</div><div class="v">' + d.cajas + '</div></div></div>' +
    '<form data-f="negedit" data-id="' + esc(d.id) + '"><label class="f">Nombre del negocio</label><input class="inp" name="nombre" required minlength="2" maxlength="80" value="' + esc(d.nombre) + '">' + rubroCampos(d.rubro) +
    '<div class="row end"><button class="btn">Guardar cambios</button></div></form>' +
    '<h3 style="margin-top:14px">Personas (' + d.miembros.length + ')</h3>' + d.miembros.map((m) => '<div class="item"><div><div class="t">' + esc(cap(m.nombre)) + ' <span class="badge">' + esc(cap(m.rol)) + '</span>' + (m.pendiente ? ' <span class="badge warn">Pendiente</span>' : '') + (m.activo ? '' : ' <span class="badge danger">Inactivo</span>') + '</div><div class="muted small">' + esc(m.email || '') + '</div></div>' +
      '<div class="actions"><button class="btn ghost sm" data-a="u-edit" data-id="' + esc(m.id) + '" data-src="det">Editar</button>' +
      '<button class="btn ' + (m.activo ? 'danger' : 'soft') + ' sm" data-a="u-activo" data-id="' + esc(m.id) + '" data-v="' + (m.activo ? '0' : '1') + '">' + (m.activo ? 'Invalidar acceso' : 'Restablecer') + '</button></div></div>').join('') +
    '<div class="row end"><button class="btn ghost" data-a="cerrar">Cerrar</button></div>', true);
};
F.negedit = async (f) => {
  const rubro = leerRubro(f); if (rubro.length < 2) throw new Error('Indica el rubro');
  await rpc('admin_editar_negocio', { p_id: f.dataset.id, p_nombre: f.nombre.value.trim(), p_rubro: rubro });
  closeModal(); toast('Negocio actualizado', 'ok'); irA('p-negocios');
};
H['u-edit'] = (el) => {
  const u = (el.dataset.src === 'det' ? S.det.miembros : S.usrs).find((x) => x.id === el.dataset.id); if (!u) return;
  modal('<h3>Editar usuario</h3><p class="muted small">' + esc(u.email || '') + (u.negocio ? ' · ' + esc(u.negocio) : '') + '</p><form data-f="uedit" data-id="' + esc(u.id) + '" data-src="' + (el.dataset.src || '') + '">' +
    '<label class="f">Nombre</label><input class="inp" name="nombre" required maxlength="60" value="' + esc(u.nombre) + '">' +
    '<label class="f">Rol</label><select class="inp" name="rol"><option value="vendedor" ' + (u.rol === 'vendedor' ? 'selected' : '') + '>Vendedor</option><option value="administrador" ' + (u.rol === 'administrador' ? 'selected' : '') + '>Administrador del negocio</option></select>' +
    '<label class="chk"><input type="checkbox" name="quitar"> Quitar de su negocio (queda sin negocio)</label>' +
    '<div class="row end"><button type="button" class="btn ghost" data-a="cerrar">Cancelar</button><button class="btn">Guardar</button></div></form>');
};
F.uedit = async (f) => {
  await rpc('admin_editar_usuario', { p_id: f.dataset.id, p_nombre: f.nombre.value.trim(), p_rol: f.rol.value, p_quitar: f.quitar.checked });
  closeModal(); toast('Usuario actualizado', 'ok'); irA(S.tab);
};

let usrQ = '';
VISTAS['p-usuarios'] = async (v, vivo) => {
  S.usrs = await rpc('admin_listar_usuarios'); if (!vivo()) return;
  v.innerHTML = '<div class="toolbar"><input class="inp" id="uq" placeholder="Buscar por nombre, correo o negocio…" value="' + esc(usrQ) + '" autocomplete="off"><span class="muted">' + S.usrs.length + ' usuarios</span></div><div id="ul"></div>';
  $('#uq').addEventListener('input', (e) => { usrQ = e.target.value.trim().toLowerCase(); pintarUsrs(); });
  pintarUsrs();
};
function pintarUsrs() {
  const el = $('#ul'); if (!el) return;
  const l = S.usrs.filter((u) => !usrQ || ((u.nombre || '') + ' ' + (u.email || '') + ' ' + (u.negocio || '')).toLowerCase().includes(usrQ));
  el.innerHTML = l.length ? l.map((u) => '<div class="item venta" data-a="u-abrir" data-nid="' + esc(u.negocio_id || '') + '"><div><div class="t">' + esc(cap(u.nombre || '—')) + (u.es_superadmin ? ' <span class="badge">Plataforma</span>' : ' <span class="badge">' + esc(cap(u.rol)) + '</span>') +
    (u.pendiente ? ' <span class="badge warn">Pendiente</span>' : '') + '</div><div class="muted small">' + esc(u.email || '') + ' · ' + (u.negocio ? esc(u.negocio) + ' (' + esc(u.rubro) + ')' : 'sin negocio') + '</div></div>' +
    '<div class="actions">' + (u.es_superadmin ? '' : '<button class="btn ghost sm" data-a="u-edit" data-id="' + esc(u.id) + '">Editar</button>' +
      '<button class="btn ' + (u.activo ? 'danger' : 'soft') + ' sm" data-a="u-activo" data-id="' + esc(u.id) + '" data-v="' + (u.activo ? '0' : '1') + '">' + (u.activo ? 'Invalidar acceso' : 'Restablecer acceso') + '</button>') + '</div></div>').join('') : '<div class="empty">Sin resultados</div>';
}
H['u-abrir'] = (el, ev) => {
  if (ev.target.closest('button,.sw')) return;
  if (!el.dataset.nid) { toast('Este usuario aún no tiene negocio', 'err'); return; }
  return H['neg-det']({ dataset: { id: el.dataset.nid } });
};
H['u-activo'] = async (el, ev) => {
  if (ev) ev.stopPropagation();
  const act = el.dataset.v === '1';
  if (!act && !(await ask('Invalidar acceso', 'Esta persona no podrá entrar ni usar NEXO hasta que le restablezcas el acceso.', { okText: 'Invalidar', danger: true }))) return;
  await rpc('admin_set_usuario_activo', { p_id: el.dataset.id, p_activo: act });
  closeModal(); toast(act ? 'Acceso restablecido' : 'Acceso invalidado', 'ok'); irA(S.tab);
};

VISTAS['p-novedades'] = async (v, vivo) => {
  const [cfgR, an] = await Promise.all([api('rest/v1/app_config?select=*&id=eq.1'), api('rest/v1/anuncios?select=*&order=creado_en.desc&limit=50')]); if (!vivo()) return;
  const c = cfgR[0] || { version_code: 1, version_name: '1.0' };
  v.innerHTML = '<div class="cols"><div class="card"><h3>Publicar anuncio</h3><p class="muted small">Lo verán todos los usuarios en la campana de novedades (web y app).</p>' +
    '<form data-f="anuncio"><label class="f">Tipo</label><select class="inp" name="tipo">' + Object.keys(TIPOS_ANUNCIO).map((k) => '<option value="' + k + '">' + TIPOS_ANUNCIO[k] + '</option>').join('') + '</select>' +
    '<label class="f">Título</label><input class="inp" name="titulo" required minlength="2" maxlength="80"><label class="f">Mensaje</label><textarea class="inp" name="mensaje" rows="4" required minlength="2" maxlength="600"></textarea>' +
    '<div class="row end"><button class="btn">Publicar</button></div></form></div>' +
    '<div class="card"><h3>Versión de la app</h3><p class="muted small">Actual: <b>v' + esc(c.version_name) + '</b> (código ' + c.version_code + '). Al subir una versión mayor, la app avisa a los usuarios que actualicen.</p>' +
    '<form data-f="version"><div class="grid2"><div><label class="f">Código (número)</label><input class="inp" name="code" type="number" min="1" step="1" required value="' + (c.version_code + 1) + '"></div>' +
    '<div><label class="f">Nombre</label><input class="inp" name="name" required maxlength="20" value="' + esc(c.version_name) + '"></div></div>' +
    '<label class="f">Novedades de esta versión</label><textarea class="inp" name="notas" rows="3" maxlength="500">' + esc(c.notas || '') + '</textarea>' +
    '<label class="f">Subir APK (.apk, máx. 50 MB)</label><input class="inp" name="apk" type="file" accept=".apk,application/vnd.android.package-archive">' +
    '<label class="f">…o enlace https del APK</label><input class="inp" name="url" type="url" placeholder="https://" value="' + esc(c.apk_url || '') + '">' +
    '<label class="chk"><input type="checkbox" name="avisar" checked> Avisar a todos con un anuncio</label>' +
    '<label class="chk"><input type="checkbox" name="obligatoria"' + (c.obligatoria ? ' checked' : '') + '> Actualización obligatoria (la app pedirá actualizar)</label>' +
    '<div class="row end"><button class="btn">Publicar versión</button></div></form></div></div>' +
    '<h3 style="margin:18px 2px 8px">Anuncios publicados</h3>' + (an.length ? an.map((a) => '<div class="item"><div><div class="t">' + esc(a.titulo) + ' <span class="badge">' + esc(TIPOS_ANUNCIO[a.tipo] || a.tipo) + '</span></div><div class="muted small">' + esc(fmtFecha(a.creado_en)) + ' · ' + esc(a.mensaje.slice(0, 90)) + (a.mensaje.length > 90 ? '…' : '') + '</div></div>' +
      '<div class="actions"><label class="sw" title="Visible"><input type="checkbox" ' + (a.activo ? 'checked' : '') + ' data-a="an-activo" data-id="' + esc(a.id) + '"><span></span></label><button class="btn ghost sm" data-a="an-del" data-id="' + esc(a.id) + '">Borrar</button></div></div>').join('') : '<div class="empty">Aún no hay anuncios</div>');
};
F.anuncio = async (f) => {
  await api('rest/v1/anuncios', { method: 'POST', body: { tipo: f.tipo.value, titulo: f.titulo.value.trim(), mensaje: f.mensaje.value.trim() } });
  toast('Anuncio publicado', 'ok'); cargarAnuncios(); irA('p-novedades');
};
F.version = async (f) => {
  const code = parseInt(f.code.value, 10), name = f.name.value.trim(); let url = f.url.value.trim();
  const file = f.apk.files[0];
  if (file) {
    if (!/\.apk$/i.test(file.name)) throw new Error('El archivo debe ser un .apk');
    if (file.size > 50 * 1024 * 1024) throw new Error('El APK pesa más de 50 MB');
    toast('Subiendo APK… no cierres la página');
    const path = 'NEXO-' + name.replace(/[^0-9A-Za-z._-]/g, '_') + '-' + code + '.apk';
    const r = await fetch(C.url + 'storage/v1/object/apk/' + path, { method: 'POST', headers: { apikey: C.key, Authorization: 'Bearer ' + ses.access, 'Content-Type': 'application/vnd.android.package-archive', 'x-upsert': 'true' }, body: file })
      .catch(() => { throw new Error('Sin conexión. Revisa tu internet.'); });
    if (!r.ok) { const j = await r.json().catch(() => ({})); throw new Error(traducir(j.message || j.error, r.status)); }
    url = C.url + 'storage/v1/object/public/apk/' + path;
  }
  await rpc('publicar_version', { p_code: code, p_name: name, p_url: url || null, p_notas: f.notas.value.trim() || null, p_obligatoria: f.obligatoria.checked, p_avisar: f.avisar.checked });
  toast('Versión publicada', 'ok'); cargarCfg(); cargarAnuncios(); irA('p-novedades');
};
H['an-activo'] = async (el) => { try { await api('rest/v1/anuncios?id=eq.' + encodeURIComponent(el.dataset.id), { method: 'PATCH', body: { activo: el.checked } }); cargarAnuncios(); } finally { irA('p-novedades'); } };
H['an-del'] = async (el) => {
  if (!(await ask('Borrar anuncio', 'Dejará de mostrarse a todos los usuarios.', { okText: 'Borrar', danger: true }))) return;
  await api('rest/v1/anuncios?id=eq.' + encodeURIComponent(el.dataset.id), { method: 'DELETE' }); cargarAnuncios(); irA('p-novedades');
};

/* ---------- eventos globales ---------- */
async function ejecutar(fn, boton) {
  if (boton) boton.disabled = true;
  try { await fn(); }
  catch (e) { toast(e.message || 'Error', 'err'); if (!ses && S.perfil) salir(); }
  finally { if (boton && boton.isConnected) boton.disabled = false; }
}
document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-a]');
  if (!el || el.tagName === 'INPUT' || el.tagName === 'SELECT') return;
  const fn = H[el.dataset.a]; if (fn) ejecutar(() => fn(el, e), null);
});
document.addEventListener('change', (e) => {
  const el = e.target.closest('input[data-a],select[data-a]'); if (!el) return;
  const fn = H[el.dataset.a]; if (fn) ejecutar(() => fn(el, e), null);
});
document.addEventListener('submit', (e) => {
  const f = e.target.closest('form[data-f]'); if (!f) return;
  e.preventDefault();
  const fn = F[f.dataset.f]; if (!fn) return;
  const b = f.querySelector('button:not([type=button])');
  ejecutar(() => fn(f), b);
});
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(); });

boot();
})();
