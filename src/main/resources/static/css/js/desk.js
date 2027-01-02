// Analiz ekranı. Betik çalışmazsa form, puan ve kelime listeleri yine kullanılabilir.
// (css/ altında durur: giriş gerektirmeyen tek statik klasör odur.)
(function () {
    'use strict';

    const form = document.getElementById('analyze-form');
    const fileInput = document.getElementById('cv-file');
    const urlInput = document.getElementById('job-url');
    const button = document.getElementById('analyze-button');
    const progress = document.getElementById('progress');
    const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;
    const PEN = 'cubic-bezier(.2, .75, .25, 1)';

    // ---------- Kaynak seçimi: PDF veya link girilince metin kutusu soluklaşır ----------

    function showSource() {
        document.getElementById('cv-sheet').classList.toggle('uses-source', fileInput.files.length > 0);
        document.getElementById('job-sheet').classList.toggle('uses-source', urlInput.value.trim() !== '');
    }
    fileInput.addEventListener('change', showSource);
    urlInput.addEventListener('input', showSource);

    const cvSheet = document.getElementById('cv-sheet');
    const hasFiles = event => event.dataTransfer && event.dataTransfer.types.includes('Files');
    cvSheet.addEventListener('dragover', event => {
        if (hasFiles(event)) {
            event.preventDefault();
            cvSheet.classList.add('is-dropping');
        }
    });
    cvSheet.addEventListener('dragleave', event => {
        if (!cvSheet.contains(event.relatedTarget)) {
            cvSheet.classList.remove('is-dropping');
        }
    });
    cvSheet.addEventListener('drop', event => {
        if (hasFiles(event)) {
            event.preventDefault();
            cvSheet.classList.remove('is-dropping');
            fileInput.files = event.dataTransfer.files;
            showSource();
        }
    });

    // ---------- Gönderme ----------

    function showTooLarge() {
        let error = document.getElementById('error-message');
        if (!error) {
            error = document.createElement('div');
            error.id = 'error-message';
            error.className = 'error';
            error.setAttribute('role', 'alert');
            form.before(error);
        }
        error.textContent = fileInput.dataset.tooLarge;
        error.scrollIntoView({ block: 'nearest' });
    }

    form.addEventListener('submit', event => {
        if (form.getAttribute('aria-busy') === 'true') {
            event.preventDefault();
            return;
        }
        // Sınırı aşan dosya sunucuya gönderilirse istek tümüyle reddedilir ve formdaki metinler kaybolur.
        // Bu yüzden boyut göndermeden önce burada denetlenir; sunucudaki sınır yine geçerlidir.
        const file = fileInput.files[0];
        if (file && file.size > Number(fileInput.dataset.maxBytes)) {
            event.preventDefault();
            showTooLarge();
            return;
        }
        form.setAttribute('aria-busy', 'true');
        button.textContent = 'Karşılaştırılıyor';
        progress.textContent = document.getElementById('use-ai').checked
            ? 'Gemini yanıtı bekleniyor, 30 saniye sürebilir.' : '';
    });

    // Geri tuşuyla önbellekten gelen sayfa "yükleniyor" durumunda kalmasın.
    addEventListener('pageshow', event => {
        if (event.persisted) {
            form.removeAttribute('aria-busy');
            button.textContent = 'Analiz Et';
            progress.textContent = '';
        }
    });

    // ---------- Dar ekranda CV / İlan sekmeleri ----------

    const tabs = document.getElementById('sheet-tabs');
    function showSheet(name) {
        form.dataset.sheet = name;
        tabs.querySelectorAll('button').forEach(tab => tab.setAttribute('aria-pressed', String(tab.dataset.show === name)));
    }
    tabs.hidden = false;
    tabs.addEventListener('click', event => {
        const tab = event.target.closest('button');
        if (tab) {
            showSheet(tab.dataset.show);
        }
    });

    const result = document.getElementById('result-card');
    // İlanda hem eşleşenler hem eksikler görünür.
    showSheet(result ? 'job' : 'cv');
    showSource();
    if (!result) {
        return;
    }

    // ---------- Kelimelerin metindeki yerleri ----------

    /** Sunucudaki gibi küçük harf; uzunluk değişmez, böylece konumlar asıl metinle aynı kalır. */
    const lower = text => text.replace(/[İı]/g, 'i').toLowerCase();

    /** E-posta ve web adresleri beceri sayılmaz; aynı uzunlukta boşlukla değiştirilir. */
    const withoutAddresses = text =>
        text.replace(/[^\s,;|()<>@]+@[^\s,;|()<>]+|(?:https?:\/\/|www\.)[^\s,;|()<>]*/gi, match => ' '.repeat(match.length));

    function pattern(keyword) {
        const words = keyword.split(/[\s\-./]+/).filter(Boolean)
            .map(word => word.replace(/[+*?^${}()|[\]\\]/g, '\\$&'));
        const dot = keyword.startsWith('.') ? '\\.' : '';
        // Sonda sürüm numarası olabilir: "Java17+".
        return new RegExp('(?<![\\p{L}\\p{N}])' + dot + words.join('[\\s\\-./]{1,20}') + '\\d*\\+?(?![\\p{L}\\p{N}+#])', 'gu');
    }

    /** @returns çakışmayan, sıralı {start, end, keyword} listesi; uzun ad önceliklidir */
    function findMarks(text, keywords) {
        const searched = lower(withoutAddresses(text));
        const marks = [];
        for (const keyword of [...keywords].sort((a, b) => b.length - a.length)) {
            let found = [...searched.matchAll(pattern(lower(keyword)))]
                .map(match => ({ start: match.index, end: match.index + match[0].length, keyword }));
            // "Go" ve "go beyond" birlikte geçiyorsa beceri olan büyük harfli yazımdır.
            const capitalized = found.filter(mark => /^\.?\p{Lu}/u.test(text.slice(mark.start, mark.end)));
            if (capitalized.length > 0) {
                found = capitalized;
            }
            marks.push(...found.filter(mark => !marks.some(other => mark.start < other.end && other.start < mark.end)));
        }
        return marks.sort((a, b) => a.start - b.start);
    }

    // ---------- İşaretli görünüm ----------

    const keywordsOf = id => [...document.querySelectorAll('#' + id + ' li')].map(item => item.textContent);
    const matched = keywordsOf('matched-keywords');
    const missing = keywordsOf('missing-keywords');

    function render(view, text, keywords) {
        view.replaceChildren();
        let position = 0;
        for (const mark of findMarks(text, keywords)) {
            const element = document.createElement('span');
            element.className = missing.includes(mark.keyword) ? 'mark miss' : 'mark hit';
            element.dataset.keyword = mark.keyword;
            element.textContent = text.slice(mark.start, mark.end);
            view.append(text.slice(position, mark.start), element);
            position = mark.end;
        }
        view.append(text.slice(position));
    }

    /** Eksik kelimelerin çevresine elle çizilmiş gibi duran bir halka koyar. */
    function drawCircles(view) {
        const elements = [...view.querySelectorAll('.miss')];
        const sizes = elements.map(element => [element.offsetWidth + 12, element.offsetHeight + 4]);
        elements.forEach((element, i) => {
            const [w, h] = sizes[i];
            const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            svg.setAttribute('viewBox', `0 0 ${w} ${h}`);
            svg.setAttribute('preserveAspectRatio', 'none');
            svg.setAttribute('aria-hidden', 'true');
            const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
            path.setAttribute('pathLength', '1');
            path.setAttribute('d', `M${w * .16} ${h * .2} C${w * .45} ${-h * .1} ${w} ${-h * .05} ${w - 1} ${h * .5}`
                + ` C${w} ${h * 1.05} ${w * .1} ${h * 1.1} ${1} ${h * .58} C${-1} ${h * .15} ${w * .3} ${h * .02} ${w * .62} ${h * .08}`);
            svg.append(path);
            element.append(svg);
        });
    }

    const sheets = ['cv', 'job'].map(name => {
        const textarea = document.getElementById(name + '-text');
        const view = document.createElement('div');
        view.id = name + '-marked';
        view.className = 'marked';
        view.tabIndex = 0;
        view.setAttribute('role', 'region');
        view.setAttribute('aria-label', name === 'cv' ? 'İşaretlenmiş CV metni' : 'İşaretlenmiş ilan metni');
        const toggle = document.createElement('button');
        toggle.type = 'button';
        toggle.className = 'quiet';
        textarea.before(view);
        textarea.parentElement.querySelector('.sheet-head').append(toggle);

        const sheet = { name, textarea, view };
        sheet.show = marked => {
            view.hidden = !marked;
            textarea.hidden = marked;
            toggle.textContent = marked ? 'Düzenle' : 'İşaretleri göster';
            if (marked) {
                // PDF'ler "ğ" harfini iki karakter olarak verebilir; NFC tek harfe birleştirir.
                render(view, textarea.value.normalize('NFC'), name === 'cv' ? matched : [...matched, ...missing]);
                drawCircles(view);
            }
        };
        toggle.addEventListener('click', () => {
            const marked = view.hidden;
            const scroll = (marked ? textarea : view).scrollTop;
            sheet.show(marked);
            const shown = marked ? view : textarea;
            shown.scrollTop = scroll;
            if (marked) {
                play(marksIn([sheet]), 0, 200);
            } else {
                shown.focus({ preventScroll: true });
            }
        });
        return sheet;
    });

    const marksIn = list => list.flatMap(sheet => [...sheet.view.querySelectorAll('.mark')]);

    // Dar ekranda gizli sayfanın ölçüsü yoktur: önce iki sayfa da görünürken çizilir.
    delete form.dataset.sheet;
    sheets.forEach(sheet => sheet.show(true));
    showSheet('job');

    // ---------- İmza an: kalem iki sayfada aynı kelimeyi aynı anda çizer, sonra eksikleri halkalar ----------

    let running = [];
    function play(marks, delay, spread) {
        if (reducedMotion) {
            return;
        }
        const order = [...matched, ...missing];
        const step = Math.min(90, spread / Math.max(order.length, 1));
        running = marks.map(mark => {
            const timing = { delay: delay + order.indexOf(mark.dataset.keyword) * step, duration: 300, easing: PEN, fill: 'backwards' };
            return mark.classList.contains('hit')
                ? mark.animate([{ transform: 'rotate(-.7deg) scaleX(0)' }, { transform: 'rotate(-.7deg) scaleX(1)' }],
                    { ...timing, pseudoElement: '::before' })
                : mark.querySelector('path').animate([{ strokeDasharray: '1 1', strokeDashoffset: 1, opacity: 0 },
                    { strokeDasharray: '1 1', strokeDashoffset: .9, opacity: 1, offset: .1 },
                    { strokeDasharray: '1 1', strokeDashoffset: 0, opacity: 1 }], timing);
        });
    }

    play(marksIn(sheets), 250, 850);
    if (!reducedMotion) {
        document.querySelectorAll('.ruler span').forEach(bar => running.push(
            bar.animate([{ transform: 'scaleX(0)' }, {}], { delay: 250, duration: 900, easing: PEN, fill: 'backwards' })));
    }
    // Kullanıcı bir şey yapmaya başlarsa animasyon beklemeden biter.
    const finish = () => running.splice(0).forEach(animation => animation.finish());
    addEventListener('pointerdown', finish, { capture: true });
    addEventListener('keydown', finish, { capture: true });

    // ---------- Kenar notundaki kelime iki sayfadaki karşılığını gösterir ----------

    let pinned = null;
    function pick(keyword) {
        document.querySelectorAll('.marked').forEach(view => {
            const marks = [...view.querySelectorAll('.mark')];
            marks.forEach(mark => mark.classList.toggle('is-picked', mark.dataset.keyword === keyword));
            view.classList.toggle('is-picking', keyword !== null);
        });
    }

    function scrollToFirst(keyword) {
        sheets.forEach(({ view }) => {
            const mark = [...view.querySelectorAll('.mark')].find(element => element.dataset.keyword === keyword);
            if (mark && view.offsetParent) {
                const top = mark.getBoundingClientRect().top - view.getBoundingClientRect().top + view.scrollTop;
                view.scrollTo({ top: top - view.clientHeight / 3, behavior: reducedMotion ? 'auto' : 'smooth' });
            }
        });
    }

    let hasNotLiteral = false;
    document.querySelectorAll('.words li').forEach(item => {
        const keyword = item.textContent;
        const isMissing = missing.includes(keyword);
        const places = sheets.filter(({ view }) =>
            [...view.querySelectorAll('.mark')].some(mark => mark.dataset.keyword === keyword));
        const word = document.createElement('button');
        word.type = 'button';
        word.textContent = keyword;
        word.setAttribute('aria-pressed', 'false');
        if (places.length < (isMissing ? 1 : 2)) {
            word.classList.add('not-literal');
            hasNotLiteral = true;
        }
        word.addEventListener('pointerenter', () => pick(keyword));
        word.addEventListener('pointerleave', () => pick(pinned));
        word.addEventListener('focus', () => pick(keyword));
        word.addEventListener('blur', () => pick(pinned));
        word.addEventListener('click', () => {
            pinned = pinned === keyword ? null : keyword;
            document.querySelectorAll('.words button').forEach(other =>
                other.setAttribute('aria-pressed', String(other.textContent === pinned)));
            if (places.length > 0 && !places.some(place => place.name === form.dataset.sheet)) {
                showSheet(places[0].name);
            }
            pick(pinned);
            if (pinned) {
                scrollToFirst(keyword);
            }
        });
        item.replaceChildren(word);
    });
    document.getElementById('not-literal-note').hidden = !hasNotLiteral;
})();
