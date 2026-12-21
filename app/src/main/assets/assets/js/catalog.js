function translateGenres(genres) {
    const names = {
        Action: "Боевик", Adventure: "Приключения", Animation: "Анимация",
        Biography: "Биография", Comedy: "Комедия", Crime: "Криминал",
        Documentary: "Документальный", Drama: "Драма", Family: "Семейный",
        Fantasy: "Фэнтези", History: "История", Horror: "Ужасы",
        Music: "Музыка", Musical: "Мюзикл", Mystery: "Детектив",
        Romance: "Мелодрама", "Sci-Fi": "Фантастика", Sport: "Спорт",
        Thriller: "Триллер", War: "Военный", Western: "Вестерн"
    };
    return (genres || []).map(genre => names[genre] || genre);
}

function formatRuntime(value) {
    if (typeof value === "number" && Number.isFinite(value)) {
        return formatRuntimeMinutes(value);
    }

    const runtime = String(value || "").trim();
    if (!runtime) return "";

    const hoursAndMinutes = runtime.match(/(\d+)\s*(?:h|hr|hours?|ч(?:ас(?:а|ов)?)?)\s*(?:(\d+)\s*(?:m|min|minutes?|м(?:ин(?:ут(?:а|ы)?)?)?))?/i);
    if (hoursAndMinutes) {
        const hours = Number(hoursAndMinutes[1]);
        const minutes = Number(hoursAndMinutes[2] || 0);
        if (minutes > 59) return runtime;
        return formatRuntimeParts(hours, minutes);
    }

    const minutesOnly = runtime.match(/^(\d+)\s*(?:m|min|minutes?|м(?:ин(?:ут(?:а|ы)?)?)?)$/i) ||
        runtime.match(/^(\d+)$/);
    if (minutesOnly) return formatRuntimeMinutes(Number(minutesOnly[1]));

    return runtime;
}

function formatRuntimeMinutes(totalMinutes) {
    if (!Number.isFinite(totalMinutes) || totalMinutes <= 0) return "";
    const hours = Math.floor(totalMinutes / 60);
    const minutes = totalMinutes % 60;
    return formatRuntimeParts(hours, minutes);
}

function formatRuntimeParts(hours, minutes) {
    const parts = [];
    if (hours) parts.push(`${hours} ч`);
    if (minutes) parts.push(`${minutes} мин`);
    return parts.join(" ");
}

async function translateToRussian(text, signal) {
    if (!text) return "";
    const url = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ru&dt=t&q=${encodeURIComponent(text)}`;
    const response = await fetch(url, { signal });
    if (!response.ok) throw new Error(`Сервис перевода ответил с кодом ${response.status}`);
    const result = await response.json();
    const translated = Array.isArray(result?.[0])
        ? result[0].map(part => Array.isArray(part) ? part[0] : "").join("")
        : "";
    if (!translated) throw new Error("Сервис перевода не вернул перевод");
    return translated;
}

async function findRussianTitles(candidates, signal) {
    const ids = [...new Set(candidates.map(candidate => candidate.imdbId).filter(id => /^tt\d+$/.test(id)))];
    if (ids.length === 0) return new Map();
    const values = ids.map(id => `"${id}"`).join(" ");
    const query = `SELECT ?imdb ?label WHERE { VALUES ?imdb { ${values} } ?item wdt:P345 ?imdb; rdfs:label ?label. FILTER(LANG(?label)="ru") }`;
    const url = `https://query.wikidata.org/sparql?format=json&query=${encodeURIComponent(query)}`;
    const response = await fetch(url, {
        signal,
        headers: { Accept: "application/sparql-results+json" }
    });
    if (!response.ok) throw new Error(`Сервис локализованных названий ответил с кодом ${response.status}`);
    const data = await response.json();
    return new Map((data.results?.bindings || []).map(binding => [
        binding.imdb.value,
        binding.label.value
    ]));
}

window.WatchlistCatalog = {
    translateGenres,
    formatRuntime,
    translateToRussian,
    findRussianTitles
};
