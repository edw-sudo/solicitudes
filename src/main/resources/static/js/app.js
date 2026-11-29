// Pide confirmacion antes de enviar formularios que tengan data-confirm.
// Sustituye a onsubmit="return confirm(...)", que la CSP bloquea.
document.addEventListener('submit', function (e) {
    var form = e.target;
    var mensaje = form.dataset.confirm;
    if (!mensaje) return;
    mensaje = mensaje.replace('{nombre}', form.dataset.nombre || '');
    if (!confirm(mensaje)) e.preventDefault();
});

// Sprint 2: valida tamaño y cantidad de archivos antes de enviar (el servidor vuelve a validar).
document.addEventListener('change', function (e) {
    var input = e.target;
    if (input.type !== 'file' || !input.dataset.maxBytes) return;
    var maxBytes = parseInt(input.dataset.maxBytes, 10);
    var maxFiles = parseInt(input.dataset.maxFiles || '0', 10);
    var mensaje = '';
    if (maxFiles && input.files.length > maxFiles) {
        mensaje = 'Puede adjuntar como máximo ' + maxFiles + ' archivos.';
    }
    for (var i = 0; i < input.files.length && !mensaje; i++) {
        if (input.files[i].size > maxBytes) {
            mensaje = '«' + input.files[i].name + '» supera el tamaño máximo de 5 MB.';
        }
    }
    var aviso = document.getElementById(input.id + '-aviso');
    if (mensaje) {
        input.value = '';
        input.classList.add('is-invalid');
        if (aviso) { aviso.textContent = mensaje; aviso.classList.remove('d-none'); }
    } else {
        input.classList.remove('is-invalid');
        if (aviso) { aviso.textContent = ''; aviso.classList.add('d-none'); }
    }
});
