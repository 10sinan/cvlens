// Gönderilen form yanıt gelene kadar "yükleniyor" görünür ve ikinci kez gönderilmez.
// Analiz formunun kendi denetimleri vardır (desk.js).
document.querySelectorAll('form[method=post]:not(#analyze-form)').forEach(form => {
    form.addEventListener('submit', event => {
        if (form.getAttribute('aria-busy') === 'true') {
            event.preventDefault();
        }
        form.setAttribute('aria-busy', 'true');
    });
});
addEventListener('pageshow', event => {
    if (event.persisted) {
        document.querySelectorAll('form[aria-busy]').forEach(form => form.removeAttribute('aria-busy'));
    }
});

// Dar ekranda menü yana kayar; açık sayfanın bağlantısı görünür başlasın.
document.querySelector('.nav-links [aria-current]')?.scrollIntoView({ block: 'nearest', inline: 'center' });
