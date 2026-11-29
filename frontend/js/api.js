// All requests go through the API Gateway on port 8080 - the frontend never
// talks to Doctor/Appointment/Billing services directly. This matches the
// backend architecture: one entry point, routed and secured centrally.
const GATEWAY_URL = "http://localhost:8080";

const Auth = {
  getAccessToken() { return localStorage.getItem("accessToken"); },
  getRefreshToken() { return localStorage.getItem("refreshToken"); },
  getUser() {
    const raw = localStorage.getItem("user");
    return raw ? JSON.parse(raw) : null;
  },
  setSession(authResponse) {
    localStorage.setItem("accessToken", authResponse.accessToken);
    localStorage.setItem("refreshToken", authResponse.refreshToken);
    localStorage.setItem("user", JSON.stringify({
      fullName: authResponse.fullName,
      email: authResponse.email,
      role: authResponse.role
    }));
  },
  clearSession() {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("refreshToken");
    localStorage.removeItem("user");
  },
  isLoggedIn() { return !!this.getAccessToken(); }
};

// Wraps fetch() with: base URL, JSON handling, Bearer token, and automatic
// silent refresh if the access token has expired (401) - the user is only
// logged out if the refresh token itself is also invalid/expired.
async function apiFetch(path, options = {}, retry = true) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  const token = Auth.getAccessToken();
  if (token) headers["Authorization"] = "Bearer " + token;

  const res = await fetch(GATEWAY_URL + path, { ...options, headers });

  if (res.status === 401 && retry && Auth.getRefreshToken()) {
    const refreshed = await tryRefreshToken();
    if (refreshed) return apiFetch(path, options, false);
  }

  let data = null;
  try { data = await res.json(); } catch (e) { /* no body */ }

  if (!res.ok) {
    const message = (data && data.message) ? data.message : `Request failed (${res.status})`;
    throw new Error(message);
  }
  return data;
}

async function tryRefreshToken() {
  try {
    const res = await fetch(GATEWAY_URL + "/api/auth/refresh", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: Auth.getRefreshToken() })
    });
    if (!res.ok) { Auth.clearSession(); return false; }
    const data = await res.json();
    Auth.setSession(data);
    return true;
  } catch (e) {
    Auth.clearSession();
    return false;
  }
}

const Api = {
  getPlatformServices: () => apiFetch("/api/platform/services"),
  register: (payload) => apiFetch("/api/auth/register", { method: "POST", body: JSON.stringify(payload) }, false),
  login: (payload) => apiFetch("/api/auth/login", { method: "POST", body: JSON.stringify(payload) }, false),

  getDoctors: (specialization) => apiFetch("/api/doctors" + (specialization ? `?specialization=${encodeURIComponent(specialization)}` : "")),
  getDoctor: (id) => apiFetch(`/api/doctors/${id}`),
  createDoctor: (payload) => apiFetch("/api/doctors", { method: "POST", body: JSON.stringify(payload) }),
  updateDoctor: (id, payload) => apiFetch(`/api/doctors/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteDoctor: (id) => apiFetch(`/api/doctors/${id}`, { method: "DELETE" }),

  getAvailableSlots: (doctorId) => apiFetch(`/api/doctors/${doctorId}/slots`),
  addSlot: (doctorId, payload) => apiFetch(`/api/doctors/${doctorId}/slots`, { method: "POST", body: JSON.stringify(payload) }),

  bookAppointment: (payload) => apiFetch("/api/appointments", { method: "POST", body: JSON.stringify(payload) }),
  myAppointments: () => apiFetch("/api/appointments/my"),
  cancelAppointment: (id) => apiFetch(`/api/appointments/${id}/cancel`, { method: "PUT" }),
  joinWaitlist: (payload) => apiFetch("/api/appointments/waitlist", { method: "POST", body: JSON.stringify(payload) }),

  myInvoices: () => apiFetch("/api/billing/my"),
  payInvoice: (id) => apiFetch(`/api/billing/${id}/pay`, { method: "PUT" })
};


// MediCare extension APIs. All calls still pass through the gateway.
async function apiUpload(path, formData) {
  const headers = {}; const token = Auth.getAccessToken(); if (token) headers.Authorization = "Bearer " + token;
  const res = await fetch(GATEWAY_URL + path, { method: "POST", headers, body: formData });
  let data = null; try { data = await res.json(); } catch (_) {}
  if (!res.ok) throw new Error(data?.message || data?.error || `Request failed (${res.status})`); return data;
}
Object.assign(Api, {
  askAI: message => apiFetch("/api/ai/chat", { method: "POST", body: JSON.stringify({ message }) }),
  explainReport: reportText => apiFetch("/api/ai/explain-report", { method: "POST", body: JSON.stringify({ reportText }) }),
  createQueueToken: department => apiFetch("/api/queue/tokens", { method: "POST", body: JSON.stringify({ department }) }),
  myQueueTokens: () => apiFetch("/api/queue/my"),
  myRecords: () => apiFetch("/api/records"),
  uploadRecord: file => { const form = new FormData(); form.append("file", file); return apiUpload("/api/records", form); },
  deleteRecord: id => apiFetch(`/api/records/${id}`, { method: "DELETE" }),
  notifications: () => apiFetch("/api/notifications"),
  markNotificationRead: id => apiFetch(`/api/notifications/${id}/read`, { method: "PATCH" }),
  analyticsSummary: () => apiFetch("/api/analytics/summary")
});

async function apiDownload(path, filename) {
  const headers = {}; const token = Auth.getAccessToken(); if (token) headers.Authorization = "Bearer " + token;
  const res = await fetch(GATEWAY_URL + path, { headers }); if (!res.ok) throw new Error(`Download failed (${res.status})`);
  const blob = await res.blob(); const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = filename || 'medical-record'; a.click(); URL.revokeObjectURL(url);
}
Api.downloadRecord = (id, filename) => apiDownload(`/api/records/${id}/download`, filename);
