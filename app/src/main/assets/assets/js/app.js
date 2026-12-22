WatchlistStorage.load().then(items => {
    const grid = document.getElementById("collection-grid");
    const dialog = document.getElementById("add-dialog");
    const detailsDialog = document.getElementById("details-dialog");
    const detailsContent = document.getElementById("details-content");
    const form = document.getElementById("media-form");
    const statusInput = document.getElementById("status");
    const watchedAtInput = document.getElementById("watched-at");
    const watchedDateField = document.getElementById("watched-date-field");
    const searchInput = document.getElementById("search-input");
    const titleInput = document.getElementById("title");
    const typeInput = document.getElementById("type");
    const yearInput = document.getElementById("year");
    const posterMessage = document.getElementById("poster-search-message");
    const posterResults = document.getElementById("poster-results");
    const genreInput = document.getElementById("genre");
    const detailsPreview = document.getElementById("details-preview");
    const detailsPreviewRating = document.getElementById("details-preview-rating");
    const detailsPreviewMeta = document.getElementById("details-preview-meta");
    const detailsPreviewDescription = document.getElementById("details-preview-description");
    const drawer = document.getElementById("drawer");
    const drawerBackdrop = document.getElementById("drawer-backdrop");
    const menuToggle = document.getElementById("menu-toggle");
    const drawerClose = document.getElementById("drawer-close");
    const breadcrumbs = document.getElementById("breadcrumbs");

    let activeStatus = "watched";
    let activeType = "all";
    let uploadedImage = "";
    let selectedPoster = "";
    let selectedCandidate = null;
    let selectedMetadata = null;
    let posterCandidates = [];
    let posterSearchTimer;
    let posterSearchController;
    let metadataController;
    let posterSearchId = 0;
    let metadataRequestId = 0;
    let suggestedYear = "";
    let suggestedGenre = "";

    // ===== Пагинация =====
    const PAGE_SIZE = 12;
    let currentFiltered = [];
    let renderedCount = 0;
    let titleCounts = new Map();
    let searchRenderTimer;

    document.getElementById("current-year").textContent = new Date().getFullYear();

    const themeStorageKey = "kad-za-kadrom-theme";
    const themeToggle = document.getElementById("theme-toggle");
    const themeColorMeta = document.getElementById("theme-color");
    const systemThemePreference = window.matchMedia("(prefers-color-scheme: light)");
    let hasSavedTheme = false;
    try {
        hasSavedTheme = ["light", "dark"].includes(localStorage.getItem(themeStorageKey));
        if (!hasSavedTheme && window.NativePrefs) {
            const nativeTheme = window.NativePrefs.get("theme", "");
            if (["light", "dark"].includes(nativeTheme)) {
                hasSavedTheme = true;
            }
        }
    } catch (error) {
        console.error("Не удалось проверить сохранённую тему.", error);
    }

    function applyTheme(theme) {
        document.documentElement.dataset.theme = theme;
        const themeLabel = theme === "dark" ? "тёмная" : "светлая";
        themeToggle.setAttribute("aria-checked", String(theme === "light"));
        themeToggle.setAttribute("aria-label", `Цветовая тема: ${themeLabel}`);
        themeToggle.title = `Текущая тема: ${themeLabel}. Нажми, чтобы переключить.`;
        themeColorMeta.content = theme === "dark" ? "#10110f" : "#f5f6f0";
    }

    applyTheme(document.documentElement.dataset.theme);
    themeToggle.addEventListener("click", () => {
        const nextTheme = document.documentElement.dataset.theme === "dark" ? "light" : "dark";
        applyTheme(nextTheme);
        hasSavedTheme = true;
        try {
            localStorage.setItem(themeStorageKey, nextTheme);
            if (window.NativePrefs) window.NativePrefs.set("theme", nextTheme);
        } catch (error) {
            console.error("Не удалось сохранить выбранную тему.", error);
            showToast("Тема переключена, но не удалось сохранить выбор.");
        }
    });

    const syncThemeWithDevice = event => {
        if (!hasSavedTheme) applyTheme(event.matches ? "light" : "dark");
    };
    if (typeof systemThemePreference.addEventListener === "function") {
        systemThemePreference.addEventListener("change", syncThemeWithDevice);
    } else {
        systemThemePreference.addListener(syncThemeWithDevice);
    }

    // ===== Бургер-меню =====
    function openDrawer() {
        drawer.classList.add("open");
        drawer.setAttribute("aria-hidden", "false");
        drawerBackdrop.hidden = false;
    }

    function closeDrawer() {
        drawer.classList.remove("open");
        drawer.setAttribute("aria-hidden", "true");
        drawerBackdrop.hidden = true;
    }

    menuToggle?.addEventListener("click", openDrawer);
    drawerClose?.addEventListener("click", closeDrawer);
    drawerBackdrop?.addEventListener("click", closeDrawer);

    async function saveItems() {
        if (await WatchlistStorage.save(items)) return true;
        showToast("Не получилось сохранить коллекцию.");
        return false;
    }

    function escapeHtml(value) {
        return String(value ?? "").replace(/[&<>"']/g, char => ({
            "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
        })[char]);
    }

    function getLocalDateValue(date = new Date()) {
        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, "0");
        const day = String(date.getDate()).padStart(2, "0");
        return `${year}-${month}-${day}`;
    }

    function formatWatchedDate(value) {
        const parts = value?.match(/^(\d{4})-(\d{2})-(\d{2})$/);
        if (!parts) return "";
        const date = new Date(Number(parts[1]), Number(parts[2]) - 1, Number(parts[3]));
        if (date.getFullYear() !== Number(parts[1]) || date.getMonth() !== Number(parts[2]) - 1 || date.getDate() !== Number(parts[3])) return "";
        return new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "long", year: "numeric" }).format(date);
    }

    function normalizeDuplicateTitle(item) {
        const title = String(item.title || "");
        const yearSuffix = item.year ? ` (${item.year})` : "";
        return (yearSuffix && title.endsWith(yearSuffix)
            ? title.slice(0, -yearSuffix.length)
            : title).toLocaleLowerCase("ru");
    }

    function formatSeasonCount(value) {
        const count = Number(value);
        if (!Number.isInteger(count) || count <= 0) return "";
        const lastTwoDigits = count % 100;
        const lastDigit = count % 10;
        const noun = lastTwoDigits >= 11 && lastTwoDigits <= 14
            ? "сезонов"
            : lastDigit === 1 ? "сезон" : lastDigit >= 2 && lastDigit <= 4 ? "сезона" : "сезонов";
        return `${count} ${noun}`;
    }

    function getSeriesSeasonCount(meta) {
        const seasons = (Array.isArray(meta.videos) ? meta.videos : [])
            .map(video => Number(video.season))
            .filter(season => Number.isInteger(season) && season > 0);
        return new Set(seasons).size;
    }

    function updateWatchedDateField() {
        const isWatched = statusInput.value === "watched";
        watchedDateField.hidden = !isWatched;
        watchedAtInput.disabled = !isWatched;
        watchedAtInput.max = getLocalDateValue();
        if (isWatched && !watchedAtInput.value) watchedAtInput.value = getLocalDateValue();
    }

    function updateCounts() {
        const watchedItems = items.filter(item => item.status !== "want");
        const wanted = items.filter(item => item.status === "want").length;
        const activeView = activeStatus === "want" ? "want" : "watched";

        document.getElementById("total-count").textContent = watchedItems.length;
        document.getElementById("nav-all").textContent = watchedItems.length;
        document.getElementById("nav-want").textContent = wanted;

        document.querySelectorAll(".nav-item").forEach(button => {
            const isActive = button.dataset.view === activeView;
            button.classList.toggle("active", isActive);
            button.setAttribute("aria-pressed", String(isActive));
        });

        document.querySelectorAll(".filter").forEach(button => {
            const isActive = button.dataset.filter === activeType;
            button.classList.toggle("active", isActive);
            button.setAttribute("aria-pressed", String(isActive));
        });

        const statusItems = items.filter(item =>
            activeStatus === "want" ? item.status === "want" : item.status !== "want"
        );
        document.getElementById("count-all").textContent = statusItems.length;
        document.getElementById("count-films").textContent = statusItems.filter(item => item.type === "Фильм").length;
        document.getElementById("count-series").textContent = statusItems.filter(item => item.type === "Сериал").length;

        document.getElementById("collection-title").textContent =
            activeStatus === "want" ? "Хочу посмотреть" : "Моя коллекция";
        document.querySelector("#open-modal span").textContent =
            activeStatus === "want" ? "Добавить в список" : "Добавить просмотренное";

        const visibleCount = statusItems.filter(item =>
            activeType === "all" || item.type === activeType
        ).length;
        const noun = activeStatus === "want" ? "в планах" : "просмотрено";
        document.getElementById("collection-subtitle").textContent = `${visibleCount} ${noun}`;

        if (breadcrumbs) {
            breadcrumbs.innerHTML = `Моя библиотека <span>/</span> ${
                activeStatus === "want" ? "Хочу посмотреть" : "Просмотренное"
            }`;
        }
    }

    function getFilteredItems() {
        const query = searchInput.value.trim().toLocaleLowerCase("ru");
        return items.filter(item => {
            const statusMatches = activeStatus === "want" ? item.status === "want" : item.status !== "want";
            const typeMatches = activeType === "all" || item.type === activeType;
            const searchMatches = `${item.title} ${item.genre || ""} ${item.year || ""}`
                .toLocaleLowerCase("ru")
                .includes(query);
            return statusMatches && typeMatches && searchMatches;
        });
    }

    function cardHtml(item) {
        const isDuplicateTitle = titleCounts.get(item.title.toLocaleLowerCase("ru")) > 1;
        const title = escapeHtml(isDuplicateTitle ? `${item.title} (${item.year || item.type})` : item.title);
        const fallbackText = escapeHtml(item.title.slice(0, 2).toUpperCase());
        const type = escapeHtml(item.type);
        const durationOrSeasons = item.type === "Сериал"
            ? formatSeasonCount(item.seasons)
            : WatchlistCatalog.formatRuntime(item.runtime);
        const meta = [isDuplicateTitle ? "" : item.year, item.genre, durationOrSeasons].filter(Boolean).map(escapeHtml).join(" · ");
        const watchedDate = item.status !== "want" ? formatWatchedDate(item.watchedAt) : "";
        const personalRating = Number(item.rating);
        const imdbRating = Number(item.imdbRating);
        const description = [item.description, item.cast ? `В ролях: ${item.cast}` : ""].filter(Boolean).map(escapeHtml).join(" ");
        const fallback = `<div class="poster-fallback" style="--poster-dark:${escapeHtml(item.color || "#31342a")};--poster-light:${escapeHtml(item.light || "#676b4b")}"><span>${fallbackText}</span></div>`;
        const poster = item.image
            ? `${fallback}<img src="${escapeHtml(item.image)}" alt="Обложка «${title}»" loading="lazy" onerror="this.style.display='none'">`
            : fallback;
        return `<article class="card">
      <div class="poster" role="button" tabindex="0" data-open-details="${escapeHtml(item.id)}" aria-label="Подробнее о фильме или сериале «${title}»">${poster}<span class="type-tag">${type}</span>${Number.isFinite(imdbRating) && imdbRating > 0 ? `<span class="imdb-rating" title="Рейтинг IMDb">IMDb ${imdbRating.toFixed(1)}</span>` : ""}${Number.isFinite(personalRating) && personalRating > 0 ? `<span class="rating" title="Моя оценка: ${personalRating.toFixed(1)} из 10"><svg viewBox="0 0 24 24"><path d="m12 2.8 2.8 5.7 6.3.9-4.5 4.4 1.1 6.2-5.7-3-5.7 3 1.1-6.2-4.5-4.4 6.3-.9z"/></svg>${personalRating.toFixed(1)}</span>` : ""}</div>
      <div class="card-info"><div style="min-width:0"><h3 class="card-title" title="${title}">${title}</h3><div class="card-meta">${meta || type}</div>${watchedDate ? `<div class="watched-date">Просмотрено ${escapeHtml(watchedDate)}</div>` : ""}</div>
      <div class="card-actions">
      <button class="status-button" type="button" data-toggle-status="${escapeHtml(item.id)}">${item.status === "want" ? "Отметить просмотренным" : "В список"}</button>
      <button class="delete-button" type="button" data-delete="${escapeHtml(item.id)}" aria-label="Удалить «${title}»" title="Удалить">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M4 7h16M10 11v6m4-6v6M5.5 7l1 13h11l1-13M9 7V4h6v3"/></svg>
      </button></div></div>${description ? `<p class="card-description">${description}</p>` : ""}
    </article>`;
    }

    function renderEmptyState() {
        const query = searchInput.value.trim();
        const isEmpty = !query && items.filter(item =>
            activeStatus === "want" ? item.status === "want" : item.status !== "want"
        ).length === 0;
        const emptyTitle = isEmpty
            ? activeStatus === "want" ? "Список пока пуст" : "Коллекция пока пуста"
            : "Ничего не нашлось";
        const emptyDescription = isEmpty
            ? activeStatus === "want" ? "Добавь фильмы и сериалы, которые хочешь посмотреть." : "Добавь первый фильм или сериал — и он появится здесь."
            : "Попробуй изменить запрос или выбрать другой фильтр.";
        grid.innerHTML = `<div class="empty-state"><strong>${emptyTitle}</strong><span>${emptyDescription}</span></div>`;
        renderedCount = 0;
        const pagination = document.getElementById("pagination");
        if (pagination) pagination.hidden = true;
    }

    function updatePagination() {
        const info = document.getElementById("pagination-info");
        const button = document.getElementById("load-more");
        const hasMore = renderedCount < currentFiltered.length;
        info.textContent = hasMore
            ? `Показано ${renderedCount} из ${currentFiltered.length}`
            : `Показаны все ${currentFiltered.length}`;
        button.hidden = !hasMore;
    }

    function renderCards(upTo, append = true) {
        if (currentFiltered.length === 0) {
            renderEmptyState();
            return;
        }
        if (!append) {
            grid.innerHTML = "";
            renderedCount = 0;
        }
        const slice = currentFiltered.slice(renderedCount, upTo);
        if (slice.length) {
            grid.insertAdjacentHTML("beforeend", slice.map(cardHtml).join(""));
        }
        renderedCount = upTo;
        const pagination = document.getElementById("pagination");
        if (pagination) pagination.hidden = false;
        updatePagination();
    }

    function loadMore() {
        if (renderedCount >= currentFiltered.length) return;
        const next = Math.min(renderedCount + PAGE_SIZE, currentFiltered.length);
        renderCards(next, true);
    }

    function scrollToCollection() {
        const anchor = document.getElementById("collection-title");
        if (!anchor) return;
        const y = anchor.getBoundingClientRect().top + window.scrollY - 12;
        if (Math.abs(window.scrollY - y) < 8) return;
        window.scrollTo({ top: Math.max(0, y), behavior: "smooth" });
    }

    function render(options = {}) {
        const { keepCount = false, scroll = false } = options;
        updateCounts();
        currentFiltered = getFilteredItems();
        titleCounts = items.reduce((counts, item) => {
            const key = item.title.toLocaleLowerCase("ru");
            counts.set(key, (counts.get(key) || 0) + 1);
            return counts;
        }, new Map());
        const previousRendered = renderedCount;
        const target = keepCount
            ? Math.min(previousRendered || PAGE_SIZE, currentFiltered.length)
            : Math.min(PAGE_SIZE, currentFiltered.length);
        if (currentFiltered.length === 0) {
            renderEmptyState();
            if (scroll) scrollToCollection();
            return;
        }
        grid.innerHTML = "";
        renderedCount = 0;
        renderCards(target, true);
        if (scroll) scrollToCollection();
    }

    function showToast(message) {
        document.querySelector(".toast")?.remove();
        const toast = document.createElement("div");
        toast.className = "toast";
        toast.textContent = message;
        document.body.append(toast);
        setTimeout(() => toast.remove(), 3000);
    }

    function openDetails(item) {
        const title = escapeHtml(item.title);
        const metadata = [
            item.year ? escapeHtml(item.year) : "",
            item.genre ? escapeHtml(item.genre) : "",
            item.type === "Сериал"
                ? escapeHtml(formatSeasonCount(item.seasons))
                : item.runtime ? escapeHtml(WatchlistCatalog.formatRuntime(item.runtime)) : ""
        ].filter(Boolean).join(" · ");
        const imdbRating = Number(item.imdbRating);
        const personalRating = Number(item.rating);
        const image = item.image
            ? `<img src="${escapeHtml(item.image)}" alt="Постер «${title}»" onerror="this.style.display='none'">`
            : "";
        const fallback = `<div class="details-poster-fallback" style="--poster-dark:${escapeHtml(item.color || "#31342a")};--poster-light:${escapeHtml(item.light || "#676b4b")}"><span>${escapeHtml(item.title.slice(0, 2).toUpperCase())}</span></div>`;
        const status = item.status === "want" ? "Хочу посмотреть" : "Просмотрено";
        const watchedDate = item.status !== "want" ? formatWatchedDate(item.watchedAt) : "";

        document.getElementById("details-title").textContent = item.title;
        document.getElementById("details-subtitle").textContent = `${item.type || "Фильм или сериал"} · ${status}`;
        detailsContent.innerHTML = `<div class="details-body">
            <div class="details-poster">${fallback}${image}</div>
            <div class="details-copy">
                ${metadata ? `<p class="details-meta">${metadata}</p>` : ""}
                <div class="details-ratings">
                    ${Number.isFinite(imdbRating) && imdbRating > 0 ? `<span class="details-rating"><strong>IMDb</strong> ${imdbRating.toFixed(1)} / 10</span>` : ""}
                    ${Number.isFinite(personalRating) && personalRating > 0 ? `<span class="details-rating details-personal-rating"><strong>Моя оценка</strong> ${personalRating.toFixed(1)} / 10</span>` : ""}
                </div>
                ${watchedDate ? `<p class="details-watched-date">Просмотрено ${escapeHtml(watchedDate)}</p>` : ""}
            </div>
        </div>
        ${item.description ? `<section class="details-section"><h3>Описание</h3><p>${escapeHtml(item.description)}</p></section>` : ""}
        ${item.cast ? `<section class="details-section"><h3>В ролях</h3><p>${escapeHtml(item.cast)}</p></section>` : ""}`;
        detailsDialog.showModal();
    }

    function showArtworkPreview(url, title, caption) {
        const preview = document.getElementById("image-preview");
        preview.src = url;
        preview.alt = `Предпросмотр обложки «${title}»`;
        preview.style.display = "block";
        document.getElementById("upload-icon").style.display = "none";
        const copy = document.getElementById("upload-copy");
        copy.firstChild.textContent = title;
        copy.querySelector("span").textContent = caption;
    }

    function clearArtwork() {
        uploadedImage = "";
        selectedPoster = "";
        document.getElementById("image-url").value = "";
        document.getElementById("image-file").value = "";
        document.getElementById("image-preview").style.display = "none";
        document.getElementById("upload-icon").style.display = "";
        const copy = document.getElementById("upload-copy");
        copy.firstChild.textContent = "Нажми, чтобы выбрать изображение";
        copy.querySelector("span").textContent = "JPG, PNG или WebP · изображение сохранится в браузере";
    }

    function resetMetadataPreview() {
        metadataController?.abort();
        metadataRequestId += 1;
        selectedMetadata = null;
        selectedCandidate = null;
        detailsPreview.classList.remove("visible");
        detailsPreviewRating.textContent = "";
        detailsPreviewMeta.textContent = "";
        detailsPreviewDescription.textContent = "";
    }

    function resetPosterSearch(message = "Начни вводить название — ищу среди фильмов и сериалов, язык ввода не важен.") {
        clearTimeout(posterSearchTimer);
        posterSearchController?.abort();
        resetMetadataPreview();
        posterSearchId += 1;
        posterCandidates = [];
        posterResults.replaceChildren();
        posterMessage.textContent = message;
    }

    function renderPosterResults() {
        posterResults.innerHTML = posterCandidates.map((candidate, index) => {
            const title = escapeHtml(candidate.localizedName || candidate.name);
            const year = escapeHtml(candidate.releaseInfo || "Год неизвестен");
            const original = candidate.localizedName && candidate.localizedName.toLocaleLowerCase("ru") !== candidate.name.toLocaleLowerCase("ru")
                ? `Оригинал: ${escapeHtml(candidate.name)}`
                : "";
            const selected = candidate.poster === selectedPoster;
            return `<button class="poster-result${selected ? " selected" : ""}" type="button" data-poster-index="${index}" aria-pressed="${selected}">
      <img src="${escapeHtml(candidate.poster)}" alt="" loading="lazy">
      <span class="poster-result-title">${title}</span>
      <span class="poster-result-year">${year}</span>
      <span class="poster-result-type">${candidate.kind === "series" ? "Сериал" : "Фильм"}</span>
      ${original ? `<span class="poster-result-original">${original}</span>` : ""}
    </button>`;
        }).join("");
    }

    async function refreshSavedRussianTitles() {
        const candidates = items.filter(item => item.imdbId && item.title);
        if (candidates.length === 0) return;
        try {
            const titles = await WatchlistCatalog.findRussianTitles(candidates);
            let changed = false;
            candidates.forEach(item => {
                const localizedTitle = titles.get(item.imdbId);
                if (localizedTitle && localizedTitle !== item.title) {
                    item.title = localizedTitle;
                    changed = true;
                }
            });
            if (changed) {
                if (await saveItems()) render({ keepCount: true });
            }
        } catch (error) {
            console.error("Не удалось обновить русские названия в коллекции.", error);
        }
    }

    async function refreshSavedSeriesSeasons() {
        const candidates = items.filter(item =>
            item.type === "Сериал" && item.imdbId && !formatSeasonCount(item.seasons)
        );
        const results = await Promise.allSettled(candidates.map(async item => {
            const url = `https://v3-cinemeta.strem.io/meta/series/${encodeURIComponent(item.imdbId)}.json`;
            const response = await fetch(url);
            if (!response.ok) throw new Error(`Каталог ответил с кодом ${response.status}`);
            const data = await response.json();
            return { item, seasons: getSeriesSeasonCount(data.meta || {}) };
        }));
        let changed = false;
        results.forEach((result, index) => {
            if (result.status === "rejected") {
                console.error(`Не удалось загрузить количество сезонов для «${candidates[index].title}».`, result.reason);
                return;
            }
            if (result.value.seasons > 0 && items.includes(result.value.item)) {
                result.value.item.seasons = result.value.seasons;
                changed = true;
            }
        });
        if (changed) {
            if (await saveItems()) render({ keepCount: true });
            else candidates.forEach(item => delete item.seasons);
        }
    }

    function updateMetadataPreview(metadata, loading = false) {
        detailsPreview.classList.add("visible");
        detailsPreviewRating.textContent = loading
            ? "Загрузка…"
            : metadata?.imdbRating ? `IMDb ★ ${Number(metadata.imdbRating).toFixed(1)} / 10` : "Рейтинг IMDb не указан";
        detailsPreviewMeta.textContent = metadata
            ? [metadata.genres.join(", "), metadata.kind === "series" ? formatSeasonCount(metadata.seasons) : WatchlistCatalog.formatRuntime(metadata.runtime)].filter(Boolean).join(" · ") || "Дополнительные сведения не найдены"
            : loading ? "Загружаю сведения из каталога…" : "Дополнительные сведения не найдены";
        detailsPreviewDescription.textContent = metadata?.description || metadata?.cast
            ? [metadata?.description, metadata?.cast ? `В ролях: ${metadata.cast}` : ""].filter(Boolean).join(" ")
            : "";
    }

    async function loadPosterMetadata(candidate, kind) {
        metadataController?.abort();
        const controller = new AbortController();
        metadataController = controller;
        const requestId = ++metadataRequestId;
        selectedMetadata = null;
        updateMetadataPreview(null, true);

        if (!candidate.imdbId) {
            updateMetadataPreview(null);
            return;
        }

        try {
            const url = `https://v3-cinemeta.strem.io/meta/${kind}/${encodeURIComponent(candidate.imdbId)}.json`;
            const response = await fetch(url, { signal: controller.signal });
            if (!response.ok) throw new Error(`Каталог ответил с кодом ${response.status}`);
            const data = await response.json();
            if (requestId !== metadataRequestId || selectedPoster !== candidate.poster) return;
            const meta = data.meta || {};
            const genres = WatchlistCatalog.translateGenres(meta.genres || (meta.genre ? meta.genre.split(",").map(value => value.trim()) : []));
            const metadata = {
                kind,
                imdbRating: /^\d+(\.\d+)?$/.test(String(meta.imdbRating || "")) ? Number(meta.imdbRating).toFixed(1) : "",
                genres,
                runtime: WatchlistCatalog.formatRuntime(meta.runtime),
                seasons: kind === "series" ? getSeriesSeasonCount(meta) : 0,
                description: "",
                cast: "",
                year: String(meta.year || meta.releaseInfo || "").match(/^\d{4}/)?.[0] || ""
            };
            const sourceDescription = meta.description || "";
            const sourceCast = Array.isArray(meta.cast) ? meta.cast.slice(0, 3).join(", ") : "";
            try {
                const translations = await Promise.all([
                    sourceDescription ? WatchlistCatalog.translateToRussian(sourceDescription, controller.signal) : "",
                    sourceCast ? WatchlistCatalog.translateToRussian(sourceCast, controller.signal) : ""
                ]);
                metadata.description = translations[0];
                metadata.cast = translations[1];
            } catch (error) {
                if (error.name === "AbortError") throw error;
                console.error("Не удалось перевести описание или имена актёров.", error);
                metadata.description = sourceDescription ? "Перевод описания временно недоступен." : "";
                metadata.cast = sourceCast ? "Перевод имён актёров временно недоступен." : "";
            }
            if (requestId !== metadataRequestId || selectedPoster !== candidate.poster) return;
            selectedMetadata = metadata;

            if (suggestedYear && yearInput.value === suggestedYear) yearInput.value = "";
            suggestedYear = "";
            if (!yearInput.value && metadata.year) {
                suggestedYear = metadata.year;
                yearInput.value = metadata.year;
            }
            if (suggestedGenre && genreInput.value === suggestedGenre) genreInput.value = "";
            suggestedGenre = "";
            const genreText = metadata.genres.join(", ");
            if (!genreInput.value && genreText) {
                suggestedGenre = genreText;
                genreInput.value = genreText;
            }
            updateMetadataPreview(metadata);
        } catch (error) {
            if (error.name === "AbortError") return;
            if (requestId !== metadataRequestId) return;
            console.error("Не удалось загрузить сведения о фильме или сериале.", error);
            updateMetadataPreview(null);
        }
    }

    function choosePoster(candidate) {
        selectedCandidate = candidate;
        selectedPoster = candidate.poster;
        typeInput.value = candidate.kind === "series" ? "Сериал" : "Фильм";
        uploadedImage = "";
        document.getElementById("image-file").value = "";
        document.getElementById("image-url").value = "";
        if (suggestedYear && yearInput.value === suggestedYear) yearInput.value = "";
        suggestedYear = "";
        if (!yearInput.value && /^\d{4}/.test(candidate.releaseInfo || "")) {
            suggestedYear = candidate.releaseInfo.match(/^\d{4}/)[0];
            yearInput.value = suggestedYear;
        }
        if (suggestedGenre && genreInput.value === suggestedGenre) genreInput.value = "";
        suggestedGenre = "";
        const localizedName = candidate.localizedName || candidate.name;
        posterMessage.textContent = `Выбран постер «${localizedName}» (${candidate.releaseInfo || "год неизвестен"}). Если это не тот вариант — выбери другой.`;
        showArtworkPreview(candidate.poster, localizedName, "Постер найден в каталоге · можно заменить своей картинкой");
        renderPosterResults();
        loadPosterMetadata(candidate, candidate.kind);
    }

    async function searchPosters() {
        const title = titleInput.value.trim();
        if (title.length < 2) {
            resetPosterSearch();
            return;
        }

        posterSearchController?.abort();
        const controller = new AbortController();
        posterSearchController = controller;
        const requestId = ++posterSearchId;
        const preferredKind = typeInput.value === "Сериал" ? "series" : "movie";
        const kinds = [preferredKind, preferredKind === "series" ? "movie" : "series"];
        posterMessage.textContent = "Ищу в каталоге фильмы и сериалы…";
        posterResults.replaceChildren();

        try {
            const searchResults = await Promise.allSettled(kinds.map(async kind => {
                const url = `https://v3-cinemeta.strem.io/catalog/${kind}/top/search=${encodeURIComponent(title)}.json`;
                const response = await fetch(url, { signal: controller.signal });
                if (!response.ok) throw new Error(`Каталог ${kind} ответил с кодом ${response.status}`);
                const data = await response.json();
                return (data.metas || [])
                    .filter(result => result.name && result.poster && result.poster.startsWith("https://"))
                    .slice(0, 5)
                    .map(result => ({
                        name: result.name,
                        releaseInfo: result.releaseInfo || "",
                        imdbId: result.imdb_id || result.id || "",
                        poster: result.poster.replace("/small/", "/medium/"),
                        kind
                    }));
            }));
            if (requestId !== posterSearchId) return;
            const successfulSearches = searchResults.filter(result => result.status === "fulfilled");
            if (successfulSearches.length === 0) throw searchResults[0].reason;
            posterCandidates = successfulSearches.flatMap(result => result.value);

            if (posterCandidates.length === 0) {
                posterMessage.textContent = successfulSearches.length < kinds.length
                    ? "Каталог временно недоступен. Попробуй ещё раз или добавь постер по ссылке/файлом."
                    : "В каталоге постер не найден. Можно вставить ссылку или загрузить изображение вручную.";
                return;
            }

            posterMessage.textContent = "Ищу официальные русские названия…";
            let russianTitles = new Map();
            try {
                russianTitles = await WatchlistCatalog.findRussianTitles(posterCandidates, controller.signal);
            } catch (error) {
                if (error.name === "AbortError") throw error;
                console.error("Не удалось загрузить локализованные названия.", error);
            }
            if (requestId !== posterSearchId) return;
            await Promise.all(posterCandidates.map(async candidate => {
                const officialTitle = russianTitles.get(candidate.imdbId);
                if (officialTitle) {
                    candidate.localizedName = officialTitle;
                    return;
                }
                try {
                    candidate.localizedName = await WatchlistCatalog.translateToRussian(candidate.name, controller.signal);
                } catch (error) {
                    if (error.name === "AbortError") throw error;
                    console.error("Не удалось перевести название из каталога.", error);
                    candidate.localizedName = "Название не переведено";
                }
            }));
            if (requestId !== posterSearchId) return;
            const normalizedQuery = title.toLocaleLowerCase("ru").replace(/[^\p{L}\p{N}]+/gu, " ").trim();
            function titleMatchScore(candidate) {
                const names = [candidate.name, candidate.localizedName || ""]
                    .map(name => name.toLocaleLowerCase("ru").replace(/[^\p{L}\p{N}]+/gu, " ").trim());
                if (names.includes(normalizedQuery)) return 3;
                if (names.some(name => name.startsWith(normalizedQuery))) return 2;
                if (names.some(name => name.includes(normalizedQuery))) return 1;
                return 0;
            }
            const preferredKind = typeInput.value === "Сериал" ? "series" : "movie";
            posterCandidates.sort((a, b) =>
                titleMatchScore(b) - titleMatchScore(a) ||
                Number(b.kind === preferredKind) - Number(a.kind === preferredKind)
            );
            renderPosterResults();
            const first = posterCandidates[0];
            choosePoster(first);
        } catch (error) {
            if (error.name === "AbortError") return;
            if (requestId !== posterSearchId) return;
            console.error("Не удалось выполнить поиск постера.", error);
            posterMessage.textContent = "Не удалось связаться с каталогом. Проверь интернет или добавь постер по ссылке/файлом.";
        }
    }

    function schedulePosterSearch() {
        if (suggestedYear && yearInput.value === suggestedYear) yearInput.value = "";
        suggestedYear = "";
        if (suggestedGenre && genreInput.value === suggestedGenre) genreInput.value = "";
        suggestedGenre = "";
        clearArtwork();
        resetPosterSearch();
        selectedCandidate = null;
        if (titleInput.value.trim().length < 2) return;
        posterSearchTimer = setTimeout(searchPosters, 450);
    }

    function setTypeFilter(filter) {
        activeType = filter;
        document.querySelectorAll(".filter").forEach(button => {
            const isActive = button.dataset.filter === filter;
            button.classList.toggle("active", isActive);
            button.setAttribute("aria-pressed", String(isActive));
        });
        render({ scroll: false });
    }

    function setView(view) {
        activeStatus = view === "want" ? "want" : "watched";
        activeType = "all";
        document.querySelectorAll(".filter").forEach(button => {
            const isActive = button.dataset.filter === "all";
            button.classList.toggle("active", isActive);
            button.setAttribute("aria-pressed", String(isActive));
        });
        document.querySelectorAll(".nav-item").forEach(button => {
            const isActive = button.dataset.view === activeStatus;
            button.classList.toggle("active", isActive);
            button.setAttribute("aria-pressed", String(isActive));
        });
        closeDrawer();
        render({ scroll: true });
    }

    document.querySelectorAll(".filter").forEach(button => {
        button.addEventListener("click", () => setTypeFilter(button.dataset.filter));
    });
    document.querySelectorAll(".nav-item").forEach(button => {
        button.addEventListener("click", () => setView(button.dataset.view));
    });
    searchInput.addEventListener("input", () => {
        clearTimeout(searchRenderTimer);
        searchRenderTimer = setTimeout(() => render(), 150);
    });

    document.getElementById("open-modal").addEventListener("click", () => {
        closeDrawer();
        statusInput.value = activeStatus;
        if (!titleInput.value.trim()) typeInput.value = activeType === "Сериал" ? "Сериал" : "Фильм";
        watchedAtInput.value = activeStatus === "watched" ? getLocalDateValue() : "";
        updateWatchedDateField();
        dialog.showModal();
    });
    statusInput.addEventListener("change", updateWatchedDateField);
    document.getElementById("close-modal").addEventListener("click", () => dialog.close());
    document.getElementById("cancel-modal").addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", event => {
        if (event.target === dialog) dialog.close();
    });
    titleInput.addEventListener("input", schedulePosterSearch);
    typeInput.addEventListener("change", schedulePosterSearch);
    posterResults.addEventListener("click", event => {
        const button = event.target.closest("[data-poster-index]");
        if (button) choosePoster(posterCandidates[Number(button.dataset.posterIndex)]);
    });

    document.getElementById("image-file").addEventListener("change", event => {
        const file = event.target.files[0];
        if (!file) return;
        posterSearchId += 1;
        posterSearchController?.abort();
        if (!file.type.startsWith("image/")) {
            showToast("Пожалуйста, выбери файл изображения.");
            event.target.value = "";
            return;
        }
        const reader = new FileReader();
        reader.onload = () => {
            const image = new Image();
            image.onload = () => {
                const maxSize = 1000;
                const scale = Math.min(1, maxSize / Math.max(image.width, image.height));
                const canvas = document.createElement("canvas");
                canvas.width = Math.round(image.width * scale);
                canvas.height = Math.round(image.height * scale);
                const context = canvas.getContext("2d");
                if (!context) {
                    showToast("Не удалось обработать это изображение.");
                    return;
                }
                context.drawImage(image, 0, 0, canvas.width, canvas.height);
                uploadedImage = canvas.toDataURL("image/jpeg", 0.82);
                selectedPoster = "";
                showArtworkPreview(uploadedImage, "Картинка выбрана", "Загруженное изображение сохранится в браузере");
                document.getElementById("image-url").value = "";
            };
            image.onerror = () => showToast("Не удалось открыть это изображение.");
            image.src = reader.result;
        };
        reader.onerror = () => showToast("Не удалось прочитать файл изображения.");
        reader.readAsDataURL(file);
    });

    document.getElementById("image-url").addEventListener("input", () => {
        const url = document.getElementById("image-url").value;
        if (!url) {
            clearArtwork();
            posterMessage.textContent = posterCandidates.length
                ? "Выбери постер из найденных результатов или добавь свой."
                : "Начни вводить название — найду подходящий постер в интернете.";
            renderPosterResults();
            return;
        }
        posterSearchId += 1;
        posterSearchController?.abort();
        uploadedImage = "";
        selectedPoster = "";
        document.getElementById("image-file").value = "";
        posterMessage.textContent = "Используется постер по ссылке.";
        showArtworkPreview(url, "Ссылка на постер добавлена", "Постер будет загружен из интернета");
        renderPosterResults();
    });

    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (!form.reportValidity()) return;
        const data = new FormData(form);
        const enteredTitle = data.get("title").trim();
        const selectedTitle = selectedCandidate?.localizedName || enteredTitle;
        const selectedYear = selectedMetadata?.year || (String(data.get("year")).match(/^\d{4}/)?.[0] || "");
        const isDuplicate = items.some(item => {
            if (selectedCandidate?.imdbId && item.imdbId === selectedCandidate.imdbId) return true;
            const canCompareTitles = !selectedCandidate?.imdbId || !item.imdbId;
            return canCompareTitles &&
                item.type === data.get("type") &&
                normalizeDuplicateTitle(item) === selectedTitle.toLocaleLowerCase("ru") &&
                String(item.year || "") === selectedYear;
        });
        if (isDuplicate) {
            showToast("Этот фильм или сериал уже есть в коллекции.");
            return;
        }
        const sameTitleExists = items.some(item =>
            item.title.toLocaleLowerCase("ru") === selectedTitle.toLocaleLowerCase("ru") &&
            item.imdbId !== selectedCandidate?.imdbId
        );
        const displayTitle = sameTitleExists && selectedYear
            ? `${selectedTitle} (${selectedYear})`
            : selectedTitle;
        const item = {
            id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
            title: displayTitle,
            type: data.get("type"),
            status: data.get("status"),
            watchedAt: data.get("status") === "watched" ? data.get("watchedAt") : "",
            year: data.get("year"),
            genre: data.get("genre").trim(),
            rating: data.get("rating"),
            imdbId: selectedCandidate?.imdbId || "",
            imdbRating: selectedMetadata?.imdbRating || "",
            runtime: selectedMetadata?.runtime || "",
            seasons: selectedMetadata?.seasons || "",
            description: selectedMetadata?.description || "",
            cast: selectedMetadata?.cast || "",
            image: uploadedImage || data.get("imageUrl").trim() || selectedPoster,
            color: "#31342a",
            light: "#676b4b"
        };
        if (!item.year) delete item.year;
        if (!item.watchedAt) delete item.watchedAt;
        if (!item.rating) delete item.rating;
        if (!item.genre) delete item.genre;
        if (!item.imdbId) delete item.imdbId;
        if (!item.imdbRating) delete item.imdbRating;
        if (!item.runtime) delete item.runtime;
        if (!item.seasons) delete item.seasons;
        if (!item.description) delete item.description;
        if (!item.cast) delete item.cast;
        items.unshift(item);
        if (!await saveItems()) {
            items.shift();
            return;
        }
        form.reset();
        uploadedImage = "";
        selectedPoster = "";
        suggestedYear = "";
        suggestedGenre = "";
        resetPosterSearch();
        clearArtwork();
        dialog.close();
        setView(item.status);
        showToast(item.status === "want" ? "Добавлено в список «Хочу посмотреть»" : "Добавлено в просмотренное");
    });

    grid.addEventListener("click", async event => {
        const statusButton = event.target.closest("[data-toggle-status]");
        if (statusButton) {
            const item = items.find(entry => entry.id === statusButton.dataset.toggleStatus);
            if (!item) return;
            const previousStatus = item.status;
            const previousWatchedAt = item.watchedAt;
            item.status = item.status === "want" ? "watched" : "want";
            if (item.status === "watched" && !item.watchedAt) item.watchedAt = getLocalDateValue();
            if (!await saveItems()) {
                item.status = previousStatus;
                if (previousWatchedAt === undefined) delete item.watchedAt;
                else item.watchedAt = previousWatchedAt;
                return;
            }
            setView(item.status);
            showToast(item.status === "watched" ? "Отмечено как просмотренное" : "Перемещено в список «Хочу посмотреть»");
            return;
        }
        const detailsTarget = event.target.closest("[data-open-details]");
        if (detailsTarget) {
            const item = items.find(entry => entry.id === detailsTarget.dataset.openDetails);
            if (item) openDetails(item);
            return;
        }
        const button = event.target.closest("[data-delete]");
        if (!button) return;
        const item = items.find(entry => entry.id === button.dataset.delete);
        if (!item) return;
        const previousItems = items;
        items = items.filter(entry => entry.id !== button.dataset.delete);
        if (!await saveItems()) {
            items = previousItems;
            return;
        }
        render({ keepCount: true });
        showToast("Запись удалена из коллекции");
    });
    grid.addEventListener("keydown", event => {
        if (event.key !== "Enter" && event.key !== " ") return;
        const poster = event.target.closest("[data-open-details]");
        if (!poster) return;
        event.preventDefault();
        const item = items.find(entry => entry.id === poster.dataset.openDetails);
        if (item) openDetails(item);
    });
    document.getElementById("close-details").addEventListener("click", () => detailsDialog.close());
    detailsDialog.addEventListener("click", event => {
        if (event.target === detailsDialog) detailsDialog.close();
    });

    document.getElementById("load-more")?.addEventListener("click", loadMore);

    // ===== Обновление приложения =====
    const updateUrl = "https://raw.githubusercontent.com/Dima2024Alekseev/kad-za-kadrom-releases/main/version.json";
    const updateButton = document.getElementById("update-button");
    const updateDialog = document.getElementById("update-dialog");
    const updateSubtitle = document.getElementById("update-subtitle");
    const updateChangelog = document.getElementById("update-changelog");
    const updateProgress = document.getElementById("update-progress");
    const updateProgressFill = document.getElementById("update-progress-fill");
    const updateProgressText = document.getElementById("update-progress-text");
    const startUpdateButton = document.getElementById("start-update");
    let pendingApkUrl = "";
    let currentUpdateInfo = null;
    let updateCheckMode = "manual";
    let postponedUpdateCode = 0;

    try {
        postponedUpdateCode = Number(localStorage.getItem("kad-za-kadrom-postponed-update") || 0);
        if (!postponedUpdateCode && window.NativePrefs) {
            postponedUpdateCode = Number(window.NativePrefs.get("postponedUpdate", "0") || 0);
        }
    } catch (error) {
        console.error("Не удалось прочитать отложенную версию обновления.", error);
    }

    function savePostponedUpdate(versionCode) {
        postponedUpdateCode = Number(versionCode) || 0;
        try {
            localStorage.setItem("kad-za-kadrom-postponed-update", String(postponedUpdateCode));
        } catch (error) {
            console.error("Не удалось сохранить отложенную версию обновления.", error);
        }
        try {
            if (window.NativePrefs) {
                window.NativePrefs.set("postponedUpdate", String(postponedUpdateCode));
            }
        } catch (error) {
            console.error("Не удалось сохранить отложенную версию обновления в NativePrefs.", error);
        }
    }

    if (window.AndroidUpdate && updateButton) {
        updateButton.hidden = false;
    }

    function openUpdateDialog(statusText = "Проверяем наличие новой версии…") {
        updateSubtitle.textContent = statusText;
        updateChangelog.textContent = "";
        updateProgress.hidden = true;
        startUpdateButton.hidden = true;
        if (!updateDialog.open) updateDialog.showModal();
    }

    function showUpdateDialogForResult(result) {
        updateSubtitle.textContent = `Доступна версия ${result.versionName} (у вас ${result.currentVersionName})`;
        updateChangelog.textContent = result.changelog || "Что нового — не указано.";
        updateProgress.hidden = true;
        startUpdateButton.hidden = false;
        startUpdateButton.disabled = false;
        startUpdateButton.textContent = "Обновить";
        if (!updateDialog.open) updateDialog.showModal();
    }

    function dismissUpdateDialog() {
        if (currentUpdateInfo) {
            savePostponedUpdate(currentUpdateInfo.versionCode);
        }
        updateDialog.close();
    }

    updateButton?.addEventListener("click", () => {
        if (!window.AndroidUpdate) return;
        closeDrawer();
        updateCheckMode = "manual";
        currentUpdateInfo = null;
        openUpdateDialog();
        window.AndroidUpdate.checkForUpdate(updateUrl);
    });

    document.getElementById("close-update")?.addEventListener("click", dismissUpdateDialog);
    document.getElementById("cancel-update")?.addEventListener("click", dismissUpdateDialog);
    updateDialog?.addEventListener("click", event => {
        if (event.target === updateDialog) dismissUpdateDialog();
    });

    startUpdateButton?.addEventListener("click", () => {
        if (!pendingApkUrl || !window.AndroidUpdate) return;
        startUpdateButton.disabled = true;
        startUpdateButton.textContent = "Загрузка…";
        updateProgress.hidden = false;
        updateProgressFill.style.width = "0%";
        updateProgressText.textContent = "0%";
        window.AndroidUpdate.downloadAndInstall(pendingApkUrl);
    });

    window.onUpdateChecked = function (result) {
        if (result.error) {
            if (updateCheckMode === "manual") {
                updateSubtitle.textContent = "Не удалось проверить обновления";
                updateChangelog.textContent = result.error;
            }
            return;
        }

        if (!result.updateAvailable) {
            currentUpdateInfo = null;
            if (updateCheckMode === "manual") {
                updateSubtitle.textContent = `У вас последняя версия (${result.currentVersionName || "—"})`;
                updateChangelog.textContent = "Обновление не требуется.";
            }
            return;
        }

        currentUpdateInfo = result;

        if (updateCheckMode === "auto") {
            if (Number(result.versionCode) <= postponedUpdateCode) return;
            if (dialog.open || detailsDialog.open || updateDialog.open) return;
        }

        pendingApkUrl = result.apkUrl;
        showUpdateDialogForResult(result);
    };

    window.onUpdateProgress = function (percent) {
        updateProgress.hidden = false;
        updateProgressFill.style.width = `${percent}%`;
        updateProgressText.textContent = `${percent}%`;
    };

    window.onUpdateInstalling = function () {
        updateSubtitle.textContent = "Открываем установщик…";
        startUpdateButton.hidden = true;
        updateProgress.hidden = true;
        setTimeout(() => updateDialog.close(), 800);
    };

    window.onUpdateError = function (message) {
        updateSubtitle.textContent = "Ошибка обновления";
        updateChangelog.textContent = message;
        startUpdateButton.disabled = false;
        startUpdateButton.textContent = "Повторить";
        startUpdateButton.hidden = false;
        updateProgress.hidden = true;
    };

    function autoCheckForUpdate() {
        if (!window.AndroidUpdate) return;
        if (dialog.open || detailsDialog.open || updateDialog.open) return;
        updateCheckMode = "auto";
        currentUpdateInfo = null;
        window.AndroidUpdate.checkForUpdate(updateUrl);
    }

    render();
    refreshSavedSeriesSeasons();
    refreshSavedRussianTitles();

    // Автопроверка обновления через 2 секунды после запуска
    setTimeout(autoCheckForUpdate, 2000);

    // Infinite scroll
    const paginationSentinel = document.getElementById("pagination-sentinel");
    if (paginationSentinel && "IntersectionObserver" in window) {
        const observer = new IntersectionObserver(entries => {
            if (entries.some(entry => entry.isIntersecting)) {
                loadMore();
            }
        }, { rootMargin: "500px 0px" });
        observer.observe(paginationSentinel);
    }

    const preloader = document.getElementById("preloader");
    if (preloader) {
        const preloaderDelay = window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 650;
        window.setTimeout(() => {
            preloader.classList.add("is-hidden");
            preloader.setAttribute("aria-hidden", "true");
            window.setTimeout(() => preloader.remove(), 600);
        }, preloaderDelay);
    }

    // ===== Запрет выделения, копирования и контекстного меню =====
    (function disableSelectionAndCopy() {
        const isEditable = target =>
            target instanceof Element &&
            target.closest("input, textarea, select, [contenteditable='true']");

        document.addEventListener("contextmenu", event => {
            if (isEditable(event.target)) return;
            event.preventDefault();
        });

        document.addEventListener("selectstart", event => {
            if (isEditable(event.target)) return;
            event.preventDefault();
        });

        document.addEventListener("copy", event => {
            if (isEditable(event.target)) return;
            event.preventDefault();
        });

        document.addEventListener("cut", event => {
            if (isEditable(event.target)) return;
            event.preventDefault();
        });

        document.addEventListener("dragstart", event => {
            if (isEditable(event.target)) return;
            event.preventDefault();
        });
    })();

    // ===== Настройки (Биометрия и Push-уведомления) =====
    const settingBiometric = document.getElementById("setting-biometric");
    const settingPush = document.getElementById("setting-push");

    if (window.NativePrefs) {
        const bioEnabled = window.NativePrefs.get("biometric_enabled", "false") === "true";
        if (settingBiometric) settingBiometric.checked = bioEnabled;

        const pushEnabled = window.NativePrefs.get("push_enabled", "true") === "true";
        if (settingPush) settingPush.checked = pushEnabled;
    }

    settingBiometric?.addEventListener("change", () => {
        if (!window.NativePrefs) return;
        if (settingBiometric.checked) {
            if (window.NativeBiometric && window.NativeBiometric.isBiometricAvailable()) {
                window.NativeBiometric.authenticate("Подтверждение", "Включить биометрическую защиту", "onSettingBiometricAuth");
                window.onSettingBiometricAuth = function(res) {
                    if (res.success) {
                        window.NativePrefs.set("biometric_enabled", "true");
                    } else {
                        settingBiometric.checked = false;
                        alert("Не удалось подтвердить биометрию: " + (res.error || "отмена"));
                    }
                };
            } else {
                settingBiometric.checked = false;
                alert("Биометрия недоступна на этом устройстве");
            }
        } else {
            window.NativePrefs.set("biometric_enabled", "false");
        }
    });

    settingPush?.addEventListener("change", () => {
        if (!window.NativePrefs) return;
        const enabled = settingPush.checked;
        window.NativePrefs.set("push_enabled", enabled ? "true" : "false");
        if (window.NativePush) {
            if (enabled) {
                window.NativePush.subscribeToTopic("updates");
            } else {
                window.NativePush.unsubscribeFromTopic("updates");
            }
        }
    });

    // ===== Резервное копирование (Экспорт и Импорт) =====
    const btnExportBackup = document.getElementById("btn-export-backup");
    const btnImportBackup = document.getElementById("btn-import-backup");
    const fileImportBackup = document.getElementById("file-import-backup");

    btnExportBackup?.addEventListener("click", async () => {
        try {
            const items = await WatchlistStorage.load();
            const cleanItems = items.map(item => {
                const copy = { ...item };
                if (typeof copy.image === "string" && copy.image.startsWith("blob:")) {
                    copy.image = "";
                }
                return copy;
            });
            const jsonString = JSON.stringify(cleanItems, null, 2);

            if (window.NativeExport) {
                window.NativeExport.exportJson(jsonString);
            } else {
                const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(jsonString);
                const downloadAnchor = document.createElement("a");
                downloadAnchor.setAttribute("href", dataStr);
                downloadAnchor.setAttribute("download", `kad-za-kadrom-backup-${new Date().toISOString().slice(0, 10)}.json`);
                document.body.appendChild(downloadAnchor);
                downloadAnchor.click();
                downloadAnchor.remove();
            }
        } catch (e) {
            alert("Не удалось создать резервную копию: " + e.message);
        }
    });

    btnImportBackup?.addEventListener("click", () => {
        fileImportBackup?.click();
    });

    fileImportBackup?.addEventListener("change", async (event) => {
        const file = event.target.files?.[0];
        if (!file) return;
        try {
            const text = await file.text();
            const importedItems = JSON.parse(text);
            if (!Array.isArray(importedItems)) {
                throw new Error("Неверный формат файла резервной копии");
            }
            if (confirm(`Импортировать ${importedItems.length} элементов? Текущая коллекция будет обновлена.`)) {
                await WatchlistStorage.save(importedItems);
                items = await WatchlistStorage.load();
                render();
                alert("Резервная копия успешно восстановлена!");
                closeDrawer();
            }
        } catch (e) {
            alert("Ошибка импорта: " + e.message);
        } finally {
            fileImportBackup.value = "";
        }
    });

    // ===== Мониторинг сети (Offline Banner) =====
    const offlineBanner = document.getElementById("offline-banner");
    window.onNetworkStatusChanged = function (isOnline) {
        if (offlineBanner) {
            offlineBanner.hidden = isOnline;
        }
    };

    if (window.NativeNetwork && typeof window.NativeNetwork.isOnline === "function") {
        const online = window.NativeNetwork.isOnline();
        if (offlineBanner) {
            offlineBanner.hidden = online;
        }
    }

    // Обработка системной кнопки «Назад» из Android (MainActivity.kt)
    window.__goBack = function () {
        if (updateDialog && updateDialog.open) { dismissUpdateDialog(); return "closed"; }
        if (detailsDialog.open) { detailsDialog.close(); return "closed"; }
        if (dialog.open) { dialog.close(); return "closed"; }
        if (drawer && drawer.classList.contains("open")) { closeDrawer(); return "closed"; }
        if (activeType !== "all") { setTypeFilter("all"); return "closed"; }
        if (activeStatus === "want") { setView("watched"); return "closed"; }
        return "exit";
    };
}).catch(error => {
    console.error("Не удалось запустить приложение.", error);
    const preloader = document.getElementById("preloader");
    if (preloader) preloader.remove();
    const toast = document.createElement("div");
    toast.className = "toast";
    toast.setAttribute("role", "alert");
    toast.textContent = "Не удалось открыть коллекцию. Перезапусти приложение.";
    document.body.append(toast);
});