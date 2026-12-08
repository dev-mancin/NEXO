<?php
$cfg = require __DIR__ . '/config.php';
header('Content-Type: text/html; charset=utf-8');
header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: same-origin');
header('X-Frame-Options: SAMEORIGIN');
header('Permissions-Policy: camera=(), microphone=(), geolocation=()');
// Content-Security-Policy con nonce: solo se ejecuta el JS propio y la conexión a Supabase.
$nonce = rtrim(strtr(base64_encode(random_bytes(16)), '+/', '-_'), '=');
$sb = rtrim($cfg['url'], '/');
header("Content-Security-Policy: default-src 'self'; script-src 'self' 'nonce-$nonce'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self' $sb; "
     . "base-uri 'self'; form-action 'self'; frame-ancestors 'self'; object-src 'none'");
if (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') header('Strict-Transport-Security: max-age=31536000');
header('Cache-Control: no-store');
$v = max(@filemtime(__DIR__ . '/assets/js/app.js'), @filemtime(__DIR__ . '/assets/css/style.css'));
?><!DOCTYPE html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#3ecf8e">
<title>NEXO · Inventario y ventas</title>
<link rel="icon" type="image/svg+xml" href="assets/favicon.svg">
<script nonce="<?= $nonce ?>">
  // Aplica el tema antes de pintar (evita el parpadeo claro/oscuro)
  (function () {
    var t = localStorage.getItem('nexo_tema');
    if (t !== 'light' && t !== 'dark') t = matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    document.documentElement.dataset.theme = t;
  })();
  window.NEXO = <?= json_encode($cfg, JSON_UNESCAPED_SLASHES | JSON_HEX_TAG | JSON_HEX_AMP) ?>;
</script>
<link rel="stylesheet" href="assets/css/style.css?v=<?= $v ?>">
</head>
<body>
<div class="bg-blob"></div>
<div id="app"><div class="splash"><div class="logo-nx big">NX</div></div></div>
<div id="toasts" aria-live="polite"></div>
<noscript><p style="padding:2rem">NEXO necesita JavaScript activado para funcionar.</p></noscript>
<script src="assets/js/app.js?v=<?= $v ?>"></script>
</body>
</html>
