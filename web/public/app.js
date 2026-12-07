const I18N = {
  cs: {
    brandSub: "Poznámky",
    noMnmlYet: "Ještě nemáš MNML?",
    authHeading: "MNML Poznámky",
    authSubtitle: "Přihlas se stejným jménem a heslem jako v MNML Launcheru.",
    signIn: "Přihlásit se",
    createAccount: "Vytvořit účet",
    usernameLabel: "Uživatelské jméno",
    passwordLabel: "Heslo",
    usernamePlaceholder: "napr. jakub",
    authFootnote: "Účet si můžeš vytvořit tady nebo přímo na stránce Poznámky v MNML Launcheru.",
    logout: "Odhlásit",
    workspaceTitle: "Poznámky",
    checklistTitle: "CHECKLIST",
    freeNotesTitle: "RYCHLÉ POZNÁMKY",
    clearCompleted: "Vymazat hotové",
    addTaskPlaceholder: "Přidat úkol…",
    emptyChecklist: "Zatím žádné úkoly. Napiš první výše.",
    newNote: "Nová poznámka",
    notePlaceholder: "Začni psát poznámku… Automaticky se synchronizuje s telefonem.",
    searchPlaceholder: "Hledat v poznámkách…",
    syncedJustNow: "Synchronizováno",
    syncing: "Synchronizuji…",
    syncError: "Chyba synchronizace",
    offline: "Offline",
    copied: "Zkopírováno do schránky",
    deletedNote: "Poznámka smazána",
    storageBannerTitle: "Databáze zatím není připojená",
    metaSummary: (tasks, notes) => `${tasks} úkolů · ${notes} poznámek`,
    justNow: "právě teď",
    minsAgo: (m) => `před ${m} min`,
    hoursAgo: (h) => `před ${h} h`,
    daysAgo: (d) => `před ${d} d`,
    copyTooltip: "Kopírovat",
    deleteTooltip: "Smazat",
    dragTooltip: "Přetáhnout pro změnu pořadí",
    errTaken: "Toto uživatelské jméno už existuje.",
    errWrong: "Nesprávné uživatelské jméno nebo heslo.",
    errInvalid: "Jméno musí mít 3–32 znaků (písmena, čísla, . _ -) a heslo alespoň 6 znaků.",
    errNetwork: "Nepodařilo se spojit se serverem."
  },
  en: {
    brandSub: "Notes",
    noMnmlYet: "Don't have MNML?",
    authHeading: "MNML Notes",
    authSubtitle: "Sign in with the same username and password you use in MNML Launcher.",
    signIn: "Sign in",
    createAccount: "Create account",
    usernameLabel: "Username",
    passwordLabel: "Password",
    usernamePlaceholder: "e.g. alex",
    authFootnote: "Create an account here or directly inside the Notes page in MNML Launcher.",
    logout: "Sign out",
    workspaceTitle: "Notes",
    checklistTitle: "CHECKLIST",
    freeNotesTitle: "QUICK NOTES",
    clearCompleted: "Clear done",
    addTaskPlaceholder: "Add item…",
    emptyChecklist: "No tasks yet. Add your first one above.",
    newNote: "New note",
    notePlaceholder: "Start typing a note… Syncs automatically with your phone.",
    searchPlaceholder: "Search notes…",
    syncedJustNow: "Synced",
    syncing: "Syncing…",
    syncError: "Sync failed",
    offline: "Offline",
    copied: "Copied to clipboard",
    deletedNote: "Note deleted",
    storageBannerTitle: "Database not connected yet",
    metaSummary: (tasks, notes) => `${tasks} tasks · ${notes} notes`,
    justNow: "just now",
    minsAgo: (m) => `${m}m ago`,
    hoursAgo: (h) => `${h}h ago`,
    daysAgo: (d) => `${d}d ago`,
    copyTooltip: "Copy",
    deleteTooltip: "Delete",
    dragTooltip: "Drag to reorder",
    errTaken: "This username is already taken.",
    errWrong: "Invalid username or password.",
    errInvalid: "Username must be 3–32 chars (a-z, 0-9, . _ -) and password at least 6 chars.",
    errNetwork: "Could not reach the server."
  }
};

const POLL_INTERVAL_MS = 15000;
const DEBOUNCE_SYNC_MS = 700;

const state = {
  lang: localStorage.getItem("mnml_lang") || (navigator.language?.toLowerCase().startsWith("cs") ? "cs" : "en"),
  authMode: "login",
  username: null,
  checklist: [],
  notes: [],
  deletedIds: {},
  revision: 0,
  lastSyncedAt: 0,
  searchQuery: "",
  syncTimer: null,
  pollTimer: null,
  isSyncing: false,
  dirty: false
};

const el = {
  authView: document.getElementById("auth-view"),
  workspaceView: document.getElementById("workspace-view"),
  storageWarning: document.getElementById("storage-warning"),
  storageWarningText: document.getElementById("storage-warning-text"),
  tabLogin: document.getElementById("tab-login"),
  tabRegister: document.getElementById("tab-register"),
  authForm: document.getElementById("auth-form"),
  inputUsername: document.getElementById("input-username"),
  inputPassword: document.getElementById("input-password"),
  btnTogglePw: document.getElementById("btn-toggle-pw"),
  btnAuthSubmit: document.getElementById("btn-auth-submit"),
  authError: document.getElementById("auth-error"),
  syncPill: document.getElementById("sync-status-pill"),
  syncText: document.getElementById("sync-status-text"),
  btnSyncNow: document.getElementById("btn-sync-now"),
  btnLang: document.getElementById("btn-lang"),
  userMenu: document.getElementById("user-menu"),
  userHandle: document.getElementById("user-handle"),
  btnLogout: document.getElementById("btn-logout"),
  workspaceMeta: document.getElementById("workspace-meta"),
  inputSearch: document.getElementById("input-search"),
  checklistCounter: document.getElementById("checklist-counter"),
  btnClearDone: document.getElementById("btn-clear-done"),
  checklistAddForm: document.getElementById("checklist-add-form"),
  inputNewTask: document.getElementById("input-new-task"),
  checklistList: document.getElementById("checklist-list"),
  checklistEmpty: document.getElementById("checklist-empty"),
  notesCounter: document.getElementById("notes-counter"),
  btnNewNote: document.getElementById("btn-new-note"),
  notesList: document.getElementById("notes-list"),
  toast: document.getElementById("toast")
};

function t(key) {
  return I18N[state.lang]?.[key] ?? I18N.en[key] ?? key;
}

function makeUuid() {
  if (crypto?.randomUUID) return crypto.randomUUID();
  return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === "x" ? r : (r & 0x3) | 0x8).toString(16);
  });
}

function formatRelativeTime(ts) {
  if (!ts) return "";
  const diffSec = Math.max(0, Math.floor((Date.now() - ts) / 1000));
  if (diffSec < 45) return t("justNow");
  const mins = Math.floor(diffSec / 60);
  if (mins < 60) return t("minsAgo")(mins);
  const hours = Math.floor(mins / 60);
  if (hours < 24) return t("hoursAgo")(hours);
  return t("daysAgo")(Math.floor(hours / 24));
}

let toastTimeout = null;
function showToast(msg) {
  el.toast.textContent = msg;
  el.toast.classList.remove("hidden");
  clearTimeout(toastTimeout);
  toastTimeout = setTimeout(() => el.toast.classList.add("hidden"), 2200);
}

function cacheKey() {
  return state.username ? `mnml_cache_${state.username}` : null;
}

function saveLocalCache() {
  const key = cacheKey();
  if (!key) return;
  try {
    localStorage.setItem(
      key,
      JSON.stringify({
        checklist: state.checklist,
        notes: state.notes,
        deletedIds: state.deletedIds,
        revision: state.revision,
        lastSyncedAt: state.lastSyncedAt
      })
    );
  } catch {
    // Ignore quota errors
  }
}

function loadLocalCache() {
  const key = cacheKey();
  if (!key) return;
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return;
    const data = JSON.parse(raw);
    if (Array.isArray(data.checklist)) state.checklist = data.checklist;
    if (Array.isArray(data.notes)) state.notes = data.notes;
    if (data.deletedIds && typeof data.deletedIds === "object") state.deletedIds = data.deletedIds;
    if (typeof data.revision === "number") state.revision = data.revision;
    if (typeof data.lastSyncedAt === "number") state.lastSyncedAt = data.lastSyncedAt;
  } catch {
    // Ignore invalid cache
  }
}

function applyLanguage() {
  document.documentElement.lang = state.lang;
  el.btnLang.textContent = state.lang.toUpperCase();
  document.querySelectorAll("[data-i18n]").forEach((node) => {
    const key = node.getAttribute("data-i18n");
    if (typeof t(key) === "string") node.textContent = t(key);
  });
  el.inputUsername.placeholder = t("usernamePlaceholder");
  el.inputNewTask.placeholder = t("addTaskPlaceholder");
  el.inputSearch.placeholder = t("searchPlaceholder");
  el.btnAuthSubmit.textContent = state.authMode === "login" ? t("signIn") : t("createAccount");
  updateSyncUi(state.isSyncing ? "syncing" : navigator.onLine ? "synced" : "offline");
  if (state.username) renderWorkspace();
}

function updateSyncUi(mode) {
  el.syncPill.dataset.state = mode;
  el.btnSyncNow.classList.toggle("spinning", mode === "syncing");
  if (mode === "syncing") {
    el.syncText.textContent = t("syncing");
  } else if (mode === "error") {
    el.syncText.textContent = t("syncError");
  } else if (mode === "offline") {
    el.syncText.textContent = t("offline");
  } else {
    const rel = state.lastSyncedAt ? ` · ${formatRelativeTime(state.lastSyncedAt)}` : "";
    el.syncText.textContent = `${t("syncedJustNow")}${rel}`;
  }
}

function setAuthMode(mode) {
  state.authMode = mode;
  const isLogin = mode === "login";
  el.tabLogin.classList.toggle("active", isLogin);
  el.tabLogin.setAttribute("aria-selected", String(isLogin));
  el.tabRegister.classList.toggle("active", !isLogin);
  el.tabRegister.setAttribute("aria-selected", String(!isLogin));
  el.inputPassword.autocomplete = isLogin ? "current-password" : "new-password";
  el.btnAuthSubmit.textContent = isLogin ? t("signIn") : t("createAccount");
  el.authError.classList.add("hidden");
}

function mapApiError(data) {
  if (data?.code === "USERNAME_TAKEN") return t("errTaken");
  if (data?.code === "WRONG_CREDENTIALS") return t("errWrong");
  if (data?.code === "INVALID_CREDENTIALS") return t("errInvalid");
  return data?.error || t("errNetwork");
}

async function apiRequest(path, options = {}) {
  const res = await fetch(path, {
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/json",
      ...(options.headers || {})
    },
    ...options
  });
  const data = await res.json().catch(() => ({ ok: false, error: `HTTP ${res.status}` }));
  return { status: res.status, data };
}

function scheduleSync() {
  state.dirty = true;
  saveLocalCache();
  clearTimeout(state.syncTimer);
  state.syncTimer = setTimeout(() => {
    syncNow();
  }, DEBOUNCE_SYNC_MS);
}

async function syncNow(quiet = false) {
  if (!state.username || state.isSyncing) return;
  if (!navigator.onLine) {
    updateSyncUi("offline");
    return;
  }

  state.isSyncing = true;
  if (!quiet) updateSyncUi("syncing");

  try {
    const payload = {
      checklist: state.checklist,
      notes: state.notes.filter((n) => n.title.trim() || n.content.trim() || n.updatedAt > 0),
      deletedIds: state.deletedIds,
      revision: state.revision
    };

    const { status, data } = await apiRequest("/api/sync", {
      method: "POST",
      body: JSON.stringify(payload)
    });

    if (status === 401) {
      enterLoggedOutState();
      return;
    }

    if (!data.ok) {
      updateSyncUi("error");
      return;
    }

    // Preserve active textarea focus & cursor while refreshing remote changes
    const activeEl = document.activeElement;
    const activeNoteId = activeEl?.dataset?.noteId || null;
    const activeTaskId = activeEl?.dataset?.taskId || null;

    state.checklist = Array.isArray(data.checklist) ? data.checklist : [];
    state.notes = Array.isArray(data.notes) ? data.notes : [];
    state.deletedIds = data.deletedIds && typeof data.deletedIds === "object" ? data.deletedIds : {};
    state.revision = Number(data.revision) || state.revision;
    state.lastSyncedAt = Number(data.syncedAt) || Date.now();
    state.dirty = false;
    saveLocalCache();

    // Only re-render DOM sections that aren't actively being typed in
    if (!activeTaskId) renderChecklist();
    if (!activeNoteId) renderNotes();
    updateCounters();
    updateSyncUi("synced");
  } catch {
    updateSyncUi("error");
  } finally {
    state.isSyncing = false;
  }
}

function enterWorkspace(username) {
  state.username = username;
  el.userHandle.textContent = `@${username}`;
  el.authView.classList.add("hidden");
  el.workspaceView.classList.remove("hidden");
  el.syncPill.classList.remove("hidden");
  el.btnSyncNow.classList.remove("hidden");
  el.userMenu.classList.remove("hidden");

  loadLocalCache();
  renderWorkspace();
  syncNow();

  clearInterval(state.pollTimer);
  state.pollTimer = setInterval(() => {
    if (!state.dirty && document.visibilityState === "visible") {
      syncNow(true);
    }
  }, POLL_INTERVAL_MS);
}

function enterLoggedOutState() {
  clearInterval(state.pollTimer);
  clearTimeout(state.syncTimer);
  state.username = null;
  state.checklist = [];
  state.notes = [];
  state.deletedIds = {};
  state.revision = 0;
  state.lastSyncedAt = 0;

  el.workspaceView.classList.add("hidden");
  el.syncPill.classList.add("hidden");
  el.btnSyncNow.classList.add("hidden");
  el.userMenu.classList.add("hidden");
  el.authView.classList.remove("hidden");
  el.inputPassword.value = "";
}

function updateCounters() {
  const openTasks = state.checklist.filter((i) => !i.checked).length;
  const completedCount = state.checklist.length - openTasks;
  const activeNotes = state.notes.filter((n) => n.title.trim() || n.content.trim()).length;

  el.checklistCounter.textContent = String(state.checklist.length);
  el.notesCounter.textContent = String(activeNotes);
  el.btnClearDone.classList.toggle("hidden", completedCount === 0);
  el.workspaceMeta.textContent = t("metaSummary")(state.checklist.length, activeNotes);
}

function autoResizeTextarea(ta) {
  ta.style.height = "auto";
  ta.style.height = `${Math.max(124, ta.scrollHeight)}px`;
}

function renderChecklist() {
  const q = state.searchQuery.trim().toLowerCase();
  const visible = q
    ? state.checklist.filter((item) => item.text.toLowerCase().includes(q))
    : state.checklist;

  el.checklistList.innerHTML = "";
  el.checklistEmpty.classList.toggle("hidden", visible.length > 0);

  visible.forEach((item, index) => {
    const li = document.createElement("li");
    li.className = `check-row${item.checked ? " checked" : ""}`;

    const toggleBtn = document.createElement("button");
    toggleBtn.type = "button";
    toggleBtn.className = "check-toggle";
    toggleBtn.setAttribute("aria-pressed", String(item.checked));
    toggleBtn.innerHTML = item.checked
      ? `<svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>`
      : "";
    toggleBtn.addEventListener("click", () => {
      item.checked = !item.checked;
      item.updatedAt = Date.now();
      renderChecklist();
      updateCounters();
      scheduleSync();
    });

    const input = document.createElement("input");
    input.type = "text";
    input.className = "check-text-input";
    input.value = item.text;
    input.dataset.taskId = item.id;
    input.maxLength = 2000;
    input.addEventListener("input", () => {
      const trimmed = input.value.trim();
      if (trimmed) {
        item.text = trimmed;
        item.updatedAt = Date.now();
        scheduleSync();
      }
    });
    input.addEventListener("blur", () => {
      if (!input.value.trim()) {
        input.value = item.text;
      }
    });

    const actions = document.createElement("div");
    actions.className = "row-actions";

    if (!q && visible.length > 1) {
      const handleBtn = document.createElement("button");
      handleBtn.type = "button";
      handleBtn.className = "drag-handle";
      handleBtn.title = t("dragTooltip");
      handleBtn.setAttribute("aria-label", t("dragTooltip"));
      handleBtn.innerHTML = `<svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M5 9h14M5 15h14"/></svg>`;
      handleBtn.addEventListener("pointerdown", (event) => {
        startChecklistDrag(event, li, item.id);
      });
      actions.appendChild(handleBtn);
    }

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "mini-icon-btn";
    delBtn.title = t("deleteTooltip");
    delBtn.innerHTML = `<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 6 6 18M6 6l12 12"/></svg>`;
    delBtn.addEventListener("click", () => {
      state.checklist = state.checklist.filter((x) => x.id !== item.id);
      state.deletedIds[item.id] = Date.now();
      renderChecklist();
      updateCounters();
      scheduleSync();
    });
    actions.appendChild(delBtn);

    li.dataset.rowId = item.id;
    li.append(toggleBtn, input, actions);
    el.checklistList.appendChild(li);
  });
}

function startChecklistDrag(event, rowEl, itemId) {
  if (event.button !== 0 && event.pointerType === "mouse") return;
  event.preventDefault();

  const handle = event.currentTarget;
  handle.setPointerCapture?.(event.pointerId);

  let anchorY = event.clientY;
  let moved = false;
  rowEl.classList.add("dragging");

  const onPointerMove = (moveEvent) => {
    const dy = moveEvent.clientY - anchorY;
    rowEl.style.transform = `translateY(${dy}px)`;

    const draggedRect = rowEl.getBoundingClientRect();
    const draggedMid = draggedRect.top + draggedRect.height / 2;

    const prevRow = rowEl.previousElementSibling;
    if (prevRow) {
      const prevRect = prevRow.getBoundingClientRect();
      if (draggedMid < prevRect.top + prevRect.height / 2) {
        const beforeTop = rowEl.offsetTop;
        el.checklistList.insertBefore(rowEl, prevRow);
        const afterTop = rowEl.offsetTop;
        const idx = state.checklist.findIndex((i) => i.id === itemId);
        if (idx > 0) {
          const [entry] = state.checklist.splice(idx, 1);
          state.checklist.splice(idx - 1, 0, entry);
          moved = true;
        }
        anchorY += afterTop - beforeTop;
        rowEl.style.transform = `translateY(${moveEvent.clientY - anchorY}px)`;
        return;
      }
    }

    const nextRow = rowEl.nextElementSibling;
    if (nextRow) {
      const nextRect = nextRow.getBoundingClientRect();
      if (draggedMid > nextRect.top + nextRect.height / 2) {
        const beforeTop = rowEl.offsetTop;
        el.checklistList.insertBefore(nextRow, rowEl);
        const afterTop = rowEl.offsetTop;
        const idx = state.checklist.findIndex((i) => i.id === itemId);
        if (idx !== -1 && idx < state.checklist.length - 1) {
          const [entry] = state.checklist.splice(idx, 1);
          state.checklist.splice(idx + 1, 0, entry);
          moved = true;
        }
        anchorY += afterTop - beforeTop;
        rowEl.style.transform = `translateY(${moveEvent.clientY - anchorY}px)`;
      }
    }
  };

  const finishDrag = () => {
    window.removeEventListener("pointermove", onPointerMove);
    window.removeEventListener("pointerup", finishDrag);
    window.removeEventListener("pointercancel", finishDrag);
    rowEl.classList.remove("dragging");
    rowEl.style.transform = "";
    if (moved) {
      scheduleSync();
    }
  };

  window.addEventListener("pointermove", onPointerMove);
  window.addEventListener("pointerup", finishDrag);
  window.addEventListener("pointercancel", finishDrag);
}

function renderNotes(focusNoteId = null) {
  const q = state.searchQuery.trim().toLowerCase();
  let list = state.notes;
  if (list.length === 0 && !q) {
    list = [{ id: makeUuid(), title: "", content: "", updatedAt: 0, pinnedToHome: false, _starter: true }];
  } else if (q) {
    list = list.filter(
      (n) =>
        (n.title || "").toLowerCase().includes(q) ||
        (n.content || "").toLowerCase().includes(q)
    );
  }

  el.notesList.innerHTML = "";

  list.forEach((note) => {
    const card = document.createElement("article");
    card.className = "note-card";

    const textarea = document.createElement("textarea");
    textarea.className = "note-textarea";
    textarea.dataset.noteId = note.id;
    textarea.placeholder = t("notePlaceholder");
    // Combine legacy title+content cleanly if a note had a title
    const initialBody =
      note.title && note.title.trim()
        ? `${note.title.trim()}\n${note.content || ""}`.trimEnd()
        : note.content || "";
    textarea.value = initialBody;

    const timeSpan = document.createElement("span");
    timeSpan.className = "note-time";
    timeSpan.textContent = note.updatedAt ? formatRelativeTime(note.updatedAt) : "";

    textarea.addEventListener("input", () => {
      autoResizeTextarea(textarea);
      const now = Date.now();
      let existing = state.notes.find((n) => n.id === note.id);
      if (!existing) {
        existing = {
          id: note.id,
          title: "",
          content: textarea.value,
          updatedAt: now,
          pinnedToHome: false
        };
        state.notes.unshift(existing);
      } else {
        existing.title = "";
        existing.content = textarea.value;
        existing.updatedAt = now;
      }
      timeSpan.textContent = formatRelativeTime(now);
      updateCounters();
      scheduleSync();
    });

    const footer = document.createElement("div");
    footer.className = "note-footer";

    const actions = document.createElement("div");
    actions.className = "note-actions";

    const copyBtn = document.createElement("button");
    copyBtn.type = "button";
    copyBtn.className = "mini-icon-btn";
    copyBtn.title = t("copyTooltip");
    copyBtn.innerHTML = `<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect width="14" height="14" x="8" y="8" rx="2"/><path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"/></svg>`;
    copyBtn.addEventListener("click", async () => {
      if (!textarea.value.trim()) return;
      try {
        await navigator.clipboard.writeText(textarea.value);
        showToast(t("copied"));
      } catch {
        // Ignore clipboard denial
      }
    });

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "mini-icon-btn";
    delBtn.title = t("deleteTooltip");
    delBtn.innerHTML = `<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18"/><path d="M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6"/><path d="M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2"/></svg>`;
    delBtn.addEventListener("click", () => {
      const exists = state.notes.some((n) => n.id === note.id);
      if (exists) {
        state.notes = state.notes.filter((n) => n.id !== note.id);
        state.deletedIds[note.id] = Date.now();
        showToast(t("deletedNote"));
        renderNotes();
        updateCounters();
        scheduleSync();
      } else {
        textarea.value = "";
        autoResizeTextarea(textarea);
      }
    });

    actions.append(copyBtn, delBtn);
    footer.append(timeSpan, actions);
    card.append(textarea, footer);
    el.notesList.appendChild(card);

    requestAnimationFrame(() => {
      autoResizeTextarea(textarea);
      if (focusNoteId && note.id === focusNoteId) {
        textarea.focus();
      }
    });
  });
}

function renderWorkspace() {
  renderChecklist();
  renderNotes();
  updateCounters();
}

// Event Listeners
el.tabLogin.addEventListener("click", () => setAuthMode("login"));
el.tabRegister.addEventListener("click", () => setAuthMode("register"));

el.btnTogglePw.addEventListener("click", () => {
  const isPw = el.inputPassword.type === "password";
  el.inputPassword.type = isPw ? "text" : "password";
});

el.authForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.authError.classList.add("hidden");

  const username = el.inputUsername.value.trim();
  const password = el.inputPassword.value;
  el.btnAuthSubmit.disabled = true;

  try {
    const endpoint = state.authMode === "login" ? "/api/auth/login" : "/api/auth/register";
    const { data } = await apiRequest(endpoint, {
      method: "POST",
      body: JSON.stringify({ username, password })
    });

    if (!data.ok) {
      el.authError.textContent = mapApiError(data);
      el.authError.classList.remove("hidden");
      return;
    }

    enterWorkspace(data.username);
  } catch {
    el.authError.textContent = t("errNetwork");
    el.authError.classList.remove("hidden");
  } finally {
    el.btnAuthSubmit.disabled = false;
  }
});

el.btnLogout.addEventListener("click", async () => {
  await apiRequest("/api/auth/logout", { method: "POST" }).catch(() => {});
  enterLoggedOutState();
});

el.btnSyncNow.addEventListener("click", () => syncNow(false));

el.btnLang.addEventListener("click", () => {
  state.lang = state.lang === "cs" ? "en" : "cs";
  localStorage.setItem("mnml_lang", state.lang);
  applyLanguage();
});

el.inputSearch.addEventListener("input", () => {
  state.searchQuery = el.inputSearch.value;
  renderChecklist();
  renderNotes();
});

el.checklistAddForm.addEventListener("submit", (e) => {
  e.preventDefault();
  const text = el.inputNewTask.value.trim();
  if (!text) return;
  const now = Date.now();
  state.checklist.unshift({
    id: makeUuid(),
    text,
    checked: false,
    createdAt: now,
    updatedAt: now
  });
  el.inputNewTask.value = "";
  renderChecklist();
  updateCounters();
  scheduleSync();
});

el.btnClearDone.addEventListener("click", () => {
  const now = Date.now();
  state.checklist.forEach((item) => {
    if (item.checked) state.deletedIds[item.id] = now;
  });
  state.checklist = state.checklist.filter((i) => !i.checked);
  renderChecklist();
  updateCounters();
  scheduleSync();
});

el.btnNewNote.addEventListener("click", () => {
  const existingEmpty = state.notes.find((n) => !n.title.trim() && !n.content.trim());
  if (existingEmpty) {
    renderNotes(existingEmpty.id);
    return;
  }
  const newNote = {
    id: makeUuid(),
    title: "",
    content: "",
    updatedAt: Date.now(),
    pinnedToHome: false
  };
  state.notes.unshift(newNote);
  renderNotes(newNote.id);
  updateCounters();
});

window.addEventListener("online", () => {
  if (state.username) syncNow(false);
});
window.addEventListener("offline", () => {
  if (state.username) updateSyncUi("offline");
});
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible" && state.username && !state.dirty) {
    syncNow(true);
  }
});

// Boot
async function init() {
  applyLanguage();

  try {
    const health = await apiRequest("/api/health");
    if (health.data?.storage === "unconfigured") {
      el.storageWarningText.textContent = health.data.error || "";
      el.storageWarning.classList.remove("hidden");
    }
  } catch {
    // Ignore health errors during offline boot
  }

  try {
    const { data } = await apiRequest("/api/auth/me");
    if (data.ok && data.authenticated && data.username) {
      enterWorkspace(data.username);
      return;
    }
  } catch {
    // Show auth screen
  }

  enterLoggedOutState();
}

init();
