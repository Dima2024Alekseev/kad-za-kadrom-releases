const DATABASE_NAME = "kad-za-kadrom";
const DATABASE_VERSION = 1;
const COLLECTION_STORE = "items";
const POSTER_STORE = "posters";
const LEGACY_KEYS = ["kad-za-kadrom-items", "kad za kadrom-collection-v1"];

function openWatchlistDatabase() {
    return new Promise((resolve, reject) => {
        const request = indexedDB.open(DATABASE_NAME, DATABASE_VERSION);
        request.onupgradeneeded = () => {
            const database = request.result;
            if (!database.objectStoreNames.contains(COLLECTION_STORE)) {
                database.createObjectStore(COLLECTION_STORE, { keyPath: "id" });
            }
            if (!database.objectStoreNames.contains(POSTER_STORE)) {
                database.createObjectStore(POSTER_STORE, { keyPath: "id" });
            }
        };
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error || new Error("Не удалось открыть IndexedDB."));
        request.onblocked = () => reject(new Error("Открытие IndexedDB заблокировано другой вкладкой."));
    });
}

function readLegacyItems() {
    for (const key of LEGACY_KEYS) {
        try {
            const raw = localStorage.getItem(key);
            if (raw === null) continue;
            const parsed = JSON.parse(raw);
            if (Array.isArray(parsed)) return parsed;
            console.error(`Старые данные коллекции «${key}» имеют неверный формат.`);
        } catch (error) {
            console.error(`Не удалось прочитать старые данные коллекции «${key}».`, error);
        }
    }

    if (window.NativePrefs) {
        try {
            const raw = window.NativePrefs.get("items", "");
            if (raw) {
                const parsed = JSON.parse(raw);
                if (Array.isArray(parsed)) return parsed;
                console.error("Старые данные коллекции в NativePrefs имеют неверный формат.");
            }
        } catch (error) {
            console.error("Не удалось прочитать старые данные коллекции из NativePrefs.", error);
        }
    }
    return [];
}

function transactionComplete(transaction) {
    return new Promise((resolve, reject) => {
        transaction.oncomplete = resolve;
        transaction.onerror = () => reject(transaction.error || new Error("Ошибка транзакции IndexedDB."));
        transaction.onabort = () => reject(transaction.error || new Error("Транзакция IndexedDB отменена."));
    });
}

function requestResult(request) {
    return new Promise((resolve, reject) => {
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error || new Error("Ошибка чтения IndexedDB."));
    });
}

async function migrateLegacyItems(database) {
    const transaction = database.transaction(COLLECTION_STORE, "readonly");
    const completion = transactionComplete(transaction);
    const count = await requestResult(transaction.objectStore(COLLECTION_STORE).count());
    await completion;
    if (count > 0) return;

    const legacyItems = readLegacyItems();
    if (legacyItems.length === 0) return;
    await persistItems(database, legacyItems);

    LEGACY_KEYS.forEach(key => {
        try {
            localStorage.removeItem(key);
        } catch (error) {
            console.error(`Не удалось удалить перенесённые данные «${key}» из localStorage.`, error);
        }
    });
    if (window.NativePrefs) {
        try {
            window.NativePrefs.remove("items");
        } catch (error) {
            console.error("Не удалось удалить перенесённую коллекцию из NativePrefs.", error);
        }
    }
}

async function persistItems(database, items) {
    const readTransaction = database.transaction(POSTER_STORE, "readonly");
    const readCompletion = transactionComplete(readTransaction);
    const existingPosters = await requestResult(readTransaction.objectStore(POSTER_STORE).getAll());
    await readCompletion;
    const postersById = new Map(existingPosters.map(poster => [poster.id, poster.blob]));
    const records = [];
    const posters = [];

    items.forEach(item => {
        const record = { ...item };
        const image = typeof record.image === "string" ? record.image : "";
        delete record.image;
        if (image.startsWith("data:image/")) {
            const [header, encoded] = image.split(",", 2);
            const mimeType = header.match(/^data:(.*?);base64$/)?.[1];
            if (!mimeType || !encoded) {
                throw new Error(`Повреждённые данные постера для записи «${item.id}».`);
            }
            const binary = atob(encoded);
            const bytes = Uint8Array.from(binary, character => character.charCodeAt(0));
            posters.push({ id: item.id, blob: new Blob([bytes], { type: mimeType }) });
        } else if (image.startsWith("blob:")) {
            const blob = postersById.get(item.id);
            if (!blob) {
                throw new Error(`Не удалось найти сохранённый постер для записи «${item.id}».`);
            }
            posters.push({ id: item.id, blob });
        } else if (image) {
            record.image = image;
        }
        records.push(record);
    });

    const collectionTransaction = database.transaction(
        [COLLECTION_STORE, POSTER_STORE],
        "readwrite"
    );
    const collectionStore = collectionTransaction.objectStore(COLLECTION_STORE);
    const posterStore = collectionTransaction.objectStore(POSTER_STORE);
    collectionStore.clear();
    posterStore.clear();
    records.forEach(record => collectionStore.put(record));
    posters.forEach(poster => posterStore.put(poster));
    await transactionComplete(collectionTransaction);
}

let databasePromise;
let saveQueue = Promise.resolve();
let activePosterUrls = new Set();

function getDatabase() {
    if (!databasePromise) {
        databasePromise = openWatchlistDatabase().catch(error => {
            databasePromise = null;
            throw error;
        });
    }
    return databasePromise;
}

window.WatchlistStorage = {
    async load() {
        try {
            const database = await getDatabase();
            await migrateLegacyItems(database);

            const transaction = database.transaction(
                [COLLECTION_STORE, POSTER_STORE],
                "readonly"
            );
            const completion = transactionComplete(transaction);
            const collectionRequest = requestResult(transaction.objectStore(COLLECTION_STORE).getAll());
            const postersRequest = requestResult(transaction.objectStore(POSTER_STORE).getAll());
            const [items, posters] = await Promise.all([collectionRequest, postersRequest]);
            await completion;
            const postersById = new Map(posters.map(poster => [poster.id, poster.blob]));

            activePosterUrls.forEach(url => URL.revokeObjectURL(url));
            activePosterUrls = new Set();

            return items.map(item => {
                const poster = postersById.get(item.id);
                if (!poster) return { ...item, image: item.image || "" };
                const url = URL.createObjectURL(poster);
                activePosterUrls.add(url);
                return { ...item, image: url };
            });
        } catch (error) {
            console.error("Не удалось загрузить коллекцию из IndexedDB.", error);
            throw error;
        }
    },
    save(items) {
        const snapshot = items.map(item => ({ ...item }));
        saveQueue = saveQueue.catch(() => {}).then(async () => {
            const database = await getDatabase();
            await persistItems(database, snapshot);
        });
        return saveQueue.then(
            () => true,
            error => {
                console.error("Не удалось сохранить коллекцию в IndexedDB.", error);
                return false;
            }
        );
    }
};
