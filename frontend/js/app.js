// ---------- Bootstrap ----------
if (!Auth.isLoggedIn()) window.location.href = "index.html";

const user = Auth.getUser();
let currentDoctors = [];
let selectedDoctorId = null;
let selectedSlotId = null;

document.getElementById('userName').textContent = user.fullName;
document.getElementById('userRole').textContent = user.role;
document.getElementById('userAvatar').textContent = user.fullName.charAt(0).toUpperCase();
document.getElementById('welcomeName').textContent = ", " + user.fullName.split(" ")[0];
if (user.role === 'ADMIN') {
  document.querySelectorAll('.admin-only').forEach(el => el.style.display = 'flex');
  document.getElementById('adminToolsLabel').style.display = 'block';
}

function logout() {
  Auth.clearSession();
  window.location.href = "index.html";
}

// ---------- Toasts ----------
function toast(message, type = 'success') {
  const container = document.getElementById('toastContainer');
  const el = document.createElement('div');
  el.className = `toast ${type}`;
  el.textContent = message;
  container.appendChild(el);
  setTimeout(() => el.remove(), 4000);
}

// ---------- View switching ----------
function showView(name) {
  document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
  document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
  document.getElementById('view-' + name).classList.add('active');
  document.querySelector(`.nav-item[data-view="${name}"]`).classList.add('active');

  if (name === 'overview') loadOverview();
  if (name === 'doctors') loadDoctors();
  if (name === 'appointments') loadAppointments();
  if (name === 'billing') loadBilling();
  if (name === 'admin') { loadAdminDoctors(); }
}

function badge(status) {
  const map = { BOOKED: 'booked', CANCELLED: 'cancelled', COMPLETED: 'completed', GENERATED: 'generated', PAID: 'paid', PENDING: 'pending' };
  return `<span class="badge badge-${map[status] || 'pending'}">${status}</span>`;
}

// ---------- Overview ----------
async function loadOverview() {
  try {
    const [appointments, invoices] = await Promise.all([Api.myAppointments(), Api.myInvoices()]);
    const upcoming = appointments.filter(a => a.status === 'BOOKED').length;
    const pending = invoices.filter(i => i.status === 'GENERATED').reduce((sum, i) => sum + (i.amount || 0), 0);

    document.getElementById('statUpcoming').textContent = upcoming;
    document.getElementById('statInvoices').textContent = invoices.length;
    document.getElementById('statPending').textContent = '₹' + pending.toFixed(2);
    if (String(user.role || '').toUpperCase() === 'ADMIN' && typeof loadServices === 'function') loadServices();

    const recent = appointments.slice(-5).reverse();
    const box = document.getElementById('recentAppointmentsBox');
    if (recent.length === 0) {
      box.innerHTML = `<div class="empty-state"><div class="big">&#128197;</div>No appointments yet. Head to "Find &amp; Book" to get started.</div>`;
    } else {
      box.innerHTML = `<table><thead><tr><th>Date</th><th>Time</th><th>Type</th><th>Status</th></tr></thead><tbody>
        ${recent.map(a => `<tr><td>${a.appointmentDate}</td><td>${a.startTime} - ${a.endTime}</td><td>${a.consultationType}</td><td>${badge(a.status)}</td></tr>`).join('')}
      </tbody></table>`;
    }
  } catch (err) {
    toast(err.message, 'error');
  }
}

// ---------- Doctors / Booking ----------
async function loadDoctors() {
  const spec = document.getElementById('specFilter').value.trim();
  const grid = document.getElementById('doctorsGrid');
  grid.innerHTML = `<p class="muted">Loading doctors...</p>`;
  try {
    currentDoctors = await Api.getDoctors(spec || undefined);
    if (currentDoctors.length === 0) {
      grid.innerHTML = `<div class="empty-state" style="grid-column:1/-1"><div class="big">&#128269;</div>No doctors found.</div>`;
      return;
    }
    grid.innerHTML = currentDoctors.map(d => `
      <div class="card doctor-card">
        <div class="top">
          <div>
            <div class="dr-name">Dr. ${d.fullName}</div>
            <span class="dr-spec">${d.specialization}</span>
          </div>
          <div class="fee">₹${d.consultationFee}</div>
        </div>
        <div class="dr-meta">${d.facility} &middot; ${d.experienceYears} yrs experience</div>
        <button class="btn btn-primary btn-sm" onclick="openBookingModal(${d.id})">View slots &amp; book</button>
      </div>
    `).join('');
  } catch (err) {
    toast(err.message, 'error');
  }
}

async function openBookingModal(doctorId) {
  selectedDoctorId = doctorId;
  selectedSlotId = null;
  const doctor = currentDoctors.find(d => d.id === doctorId);
  document.getElementById('modalDoctorName').textContent = `Dr. ${doctor.fullName}`;
  document.getElementById('modalDoctorMeta').textContent = `${doctor.specialization} · ${doctor.facility} · ₹${doctor.consultationFee}`;
  document.getElementById('confirmBookBtn').disabled = true;
  document.getElementById('bookingModal').classList.add('show');

  const slotGrid = document.getElementById('modalSlotGrid');
  slotGrid.innerHTML = `<p class="muted">Loading slots...</p>`;
  try {
    const slots = await Api.getAvailableSlots(doctorId);
    if (slots.length === 0) {
      slotGrid.innerHTML = `<p class="muted">No available slots right now. Please check back later.</p>`;
      return;
    }
    slotGrid.innerHTML = slots.map(s => `
      <div class="slot-pill" data-slot="${s.id}" onclick="selectSlot(${s.id})">${s.date}<br>${s.startTime}</div>
    `).join('');
  } catch (err) {
    slotGrid.innerHTML = `<p class="muted">Could not load slots.</p>`;
    toast(err.message, 'error');
  }
}

function selectSlot(slotId) {
  selectedSlotId = slotId;
  document.querySelectorAll('.slot-pill').forEach(el => el.classList.remove('selected'));
  document.querySelector(`.slot-pill[data-slot="${slotId}"]`).classList.add('selected');
  document.getElementById('confirmBookBtn').disabled = false;
}

function closeModal() {
  document.getElementById('bookingModal').classList.remove('show');
}

async function confirmBooking() {
  if (!selectedSlotId) return;
  const btn = document.getElementById('confirmBookBtn');
  btn.disabled = true; btn.innerHTML = '<span class="spinner"></span> Booking...';
  try {
    await Api.bookAppointment({
      doctorId: selectedDoctorId,
      slotId: selectedSlotId,
      consultationType: document.getElementById('consultationType').value
    });
    toast('Appointment booked successfully!', 'success');
    closeModal();
    showView('appointments');
  } catch (err) {
    // This is where the optimistic-locking conflict (409) surfaces if someone
    // else booked the same slot a moment earlier.
    toast(err.message, 'error');
    btn.textContent = 'Confirm Booking';
    openBookingModal(selectedDoctorId); // refresh slot list
  }
}

// ---------- My Appointments ----------
async function loadAppointments() {
  const box = document.getElementById('appointmentsBox');
  box.innerHTML = `<p class="muted">Loading...</p>`;
  try {
    const appointments = await Api.myAppointments();
    if (appointments.length === 0) {
      box.innerHTML = `<div class="empty-state"><div class="big">&#128197;</div>No appointments yet.</div>`;
      return;
    }
    box.innerHTML = `<table><thead><tr><th>Date</th><th>Time</th><th>Type</th><th>Status</th><th>Invoice</th><th></th></tr></thead><tbody>
      ${appointments.slice().reverse().map(a => `
        <tr>
          <td>${a.appointmentDate}</td>
          <td>${a.startTime} - ${a.endTime}</td>
          <td>${a.consultationType}</td>
          <td>${badge(a.status)}</td>
          <td>${a.invoiceId ? '#' + a.invoiceId : (badge('PENDING'))}</td>
          <td>${a.status === 'BOOKED' ? `<button class="btn btn-danger btn-sm" onclick="cancelAppointment(${a.id})">Cancel</button>` : ''}</td>
        </tr>
      `).join('')}
    </tbody></table>`;
  } catch (err) {
    toast(err.message, 'error');
  }
}

async function cancelAppointment(id) {
  if (!confirm('Cancel this appointment?')) return;
  try {
    await Api.cancelAppointment(id);
    toast('Appointment cancelled.', 'success');
    loadAppointments();
  } catch (err) {
    toast(err.message, 'error');
  }
}

// ---------- Billing ----------
async function loadBilling() {
  const box = document.getElementById('billingBox');
  box.innerHTML = `<p class="muted">Loading...</p>`;
  try {
    const invoices = await Api.myInvoices();
    if (invoices.length === 0) {
      box.innerHTML = `<div class="empty-state"><div class="big">&#128179;</div>No invoices yet.</div>`;
      return;
    }
    box.innerHTML = `<table><thead><tr><th>Invoice</th><th>Type</th><th>Amount</th><th>Status</th><th></th></tr></thead><tbody>
      ${invoices.slice().reverse().map(i => `
        <tr>
          <td>#${i.id}</td>
          <td>${i.consultationType}</td>
          <td>₹${i.amount != null ? i.amount.toFixed(2) : '—'}</td>
          <td>${badge(i.status)}</td>
          <td>${i.status === 'GENERATED' ? `<button class="btn btn-primary btn-sm" onclick="payInvoice(${i.id})">Mark Paid</button>` : ''}</td>
        </tr>
      `).join('')}
    </tbody></table>`;
  } catch (err) {
    toast(err.message, 'error');
  }
}

async function payInvoice(id) {
  try {
    await Api.payInvoice(id);
    toast('Invoice marked as paid.', 'success');
    loadBilling();
  } catch (err) {
    toast(err.message, 'error');
  }
}

// ---------- Admin ----------
async function loadAdminDoctors() {
  const box = document.getElementById('adminDoctorsBox');
  const select = document.getElementById('slotDoctorId');
  box.innerHTML = `<p class="muted">Loading...</p>`;
  try {
    const doctors = await Api.getDoctors();
    select.innerHTML = doctors.map(d => `<option value="${d.id}">Dr. ${d.fullName} (${d.specialization})</option>`).join('');
    if (doctors.length === 0) {
      box.innerHTML = `<div class="empty-state"><div class="big">&#128104;&#8205;&#9877;</div>No doctors added yet.</div>`;
      return;
    }
    box.innerHTML = `<table><thead><tr><th>Name</th><th>Specialization</th><th>Facility</th><th>Fee</th><th></th></tr></thead><tbody>
      ${doctors.map(d => `
        <tr>
          <td>Dr. ${d.fullName}</td>
          <td>${d.specialization}</td>
          <td>${d.facility}</td>
          <td>₹${d.consultationFee}</td>
          <td><button class="btn btn-danger btn-sm" onclick="deleteDoctor(${d.id})">Delete</button></td>
        </tr>
      `).join('')}
    </tbody></table>`;
  } catch (err) {
    toast(err.message, 'error');
  }
}

async function handleAddDoctor(e) {
  e.preventDefault();
  try {
    await Api.createDoctor({
      fullName: document.getElementById('dFullName').value,
      specialization: document.getElementById('dSpecialization').value,
      email: document.getElementById('dEmail').value,
      phone: document.getElementById('dPhone').value,
      facility: document.getElementById('dFacility').value,
      consultationFee: parseFloat(document.getElementById('dFee').value),
      experienceYears: parseInt(document.getElementById('dExp').value || 0)
    });
    toast('Doctor added.', 'success');
    e.target.reset();
    loadAdminDoctors();
  } catch (err) {
    toast(err.message, 'error');
  }
  return false;
}

async function handleAddSlot(e) {
  e.preventDefault();
  try {
    await Api.addSlot(document.getElementById('slotDoctorId').value, {
      date: document.getElementById('slotDate').value,
      startTime: document.getElementById('slotStart').value,
      endTime: document.getElementById('slotEnd').value
    });
    toast('Slot added.', 'success');
    e.target.reset();
  } catch (err) {
    toast(err.message, 'error');
  }
  return false;
}

async function deleteDoctor(id) {
  if (!confirm('Delete this doctor profile?')) return;
  try {
    await Api.deleteDoctor(id);
    toast('Doctor deleted.', 'success');
    loadAdminDoctors();
  } catch (err) {
    toast(err.message, 'error');
  }
}

// ---------- Init ----------
loadOverview();

// ---------- Platform service discovery ----------
const serviceMeta = {
  'EUREKA-SERVER': { title: 'Eureka Discovery Server', port: '8761', description: 'Service registry and discovery control plane', icon: '⌘', kind: 'registry' },
  'API-GATEWAY': { title: 'API Gateway', port: '8080', description: 'Central routing, JWT verification and request entry point', icon: '⇄', kind: 'gateway' },
  'AUTH-SERVICE': { title: 'Auth Service', port: '8081', description: 'User identity, registration, login and token lifecycle', icon: '♙', kind: 'auth' },
  'DOCTOR-SERVICE': { title: 'Doctor Service', port: '8082', description: 'Doctor profiles, specializations and availability slots', icon: '⚕', kind: 'doctor' },
  'APPOINTMENT-SERVICE': { title: 'Appointment Service', port: '8083', description: 'Bookings, cancellations, waitlist and coordination', icon: '▦', kind: 'appointment' },
  'BILLING-SERVICE': { title: 'Billing Service', port: '8084', description: 'Consultation pricing, invoices and payment status', icon: '₹', kind: 'billing' }
};

async function loadServices() {
  const grid = document.getElementById('servicesGrid');
  if (!grid) return;
  grid.innerHTML = '<div class="empty-state">Connecting to Eureka through the API Gateway…</div>';
  try {
    const data = await Api.getPlatformServices();
    const services = Array.isArray(data) ? data : (data.services || []);
    const byId = new Map(services.map(s => [String(s.serviceId || s.name || '').toUpperCase(), s]));
    const ordered = Object.keys(serviceMeta).map(id => {
      const found = byId.get(id);
      if (found) return found;
      return { serviceId: id, status: 'NOT REGISTERED', instanceCount: 0, instances: [] };
    });
    const active = ordered.filter(s => String(s.status).toUpperCase() === 'UP').length;
    const instances = ordered.reduce((n, s) => n + (Number(s.instanceCount) || (s.instances || []).length || 0), 0);
    document.getElementById('registeredCount').textContent = `${active}/${ordered.length}`;
    document.getElementById('instanceCount').textContent = instances;
    document.getElementById('serviceNavCount').textContent = active;
    document.getElementById('statServices').textContent = `${active}/11`;
    document.getElementById('registryTimestamp').textContent = 'UPDATED ' + new Date().toLocaleTimeString();
    grid.innerHTML = ordered.map(s => {
      const id = String(s.serviceId || '').toUpperCase();
      const meta = serviceMeta[id] || { title: id, port: '—', description: 'Registered application service', icon: '◇' };
      const up = String(s.status).toUpperCase() === 'UP';
      const list = s.instances || [];
      const count = Number(s.instanceCount) || list.length;
      return `<article class="service-card"><div class="service-card-top"><span class="service-icon ${meta.kind || ''}">${meta.icon}</span><span class="service-status ${up ? 'up' : 'down'}"><i></i>${up ? 'UP' : 'NOT REGISTERED'}</span></div><h3>${meta.title}</h3><p>${meta.description}</p><div class="service-card-meta"><span>PORT <b>${meta.port}</b></span><span>INSTANCES <b>${count}</b></span></div>${list.length ? `<div class="instance-list">${list.map(i => `<span class="instance-chip">${i.host || 'instance'}:${i.port || meta.port}</span>`).join('')}</div>` : '<div class="instance-list"><span class="instance-chip muted-chip">No registered instance</span></div>'}</article>`;
    }).join('');
  } catch (err) {
    document.getElementById('registeredCount').textContent = '—';
    document.getElementById('instanceCount').textContent = '—';
    document.getElementById('registryTimestamp').textContent = 'REGISTRY UNAVAILABLE';
    grid.innerHTML = `<div class="empty-state service-error"><div class="big">⚠</div><b>Unable to retrieve the Eureka registry</b><p>${err.message || 'Check that Eureka, all services and the API Gateway are running.'}</p><button class="btn btn-outline" onclick="loadServices()">Try again</button></div>`;
  }
}

function toggleSidebar() { document.getElementById('sidebar').classList.toggle('mobile-open'); }
function toggleTheme() { document.body.classList.toggle('dark-theme'); localStorage.setItem('medicareTheme', document.body.classList.contains('dark-theme') ? 'dark' : 'light'); }
function refreshCurrentView() {
  const active = document.querySelector('.view.active');
  if (!active) return;
  const name = active.id.replace('view-', '');
  if (name === 'services') loadServices();
  else if (name === 'overview') loadOverview();
  else if (name === 'doctors') loadDoctors();
  else if (name === 'appointments') loadAppointments();
  else if (name === 'billing') loadBilling();
  else if (name === 'admin') loadAdminDoctors();
}

// Replace the original view switcher so all platform pages can be navigated.
const originalShowView = showView;
showView = function(name) {
  const restrictedPages = ['services', 'architecture', 'admin', 'analytics'];
  const isAdmin = String(user.role || '').toUpperCase() === 'ADMIN';
  if (restrictedPages.includes(name) && !isAdmin) {
    toast('You do not have permission to access this page.', 'error');
    name = 'overview';
  }
  document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
  document.querySelectorAll('.nav-item').forEach(n => n.classList.remove('active'));
  const view = document.getElementById('view-' + name);
  if (!view) return;
  view.classList.add('active');
  const nav = document.querySelector(`.nav-item[data-view="${name}"]`);
  if (nav) nav.classList.add('active');
  const titles = { overview: 'Overview', doctors: 'Find a Doctor', appointments: 'Appointments', billing: 'Billing & Invoices', profile: 'My Profile', help: 'Help & Support', services: 'System Monitoring', architecture: 'System Architecture', admin: 'Administration', records: 'Medical Records', ai: 'AI Health Assistant', queue: 'Hospital Queue', notifications: 'Notifications', analytics: 'Admin Analytics' };
  document.getElementById('pageCrumb').textContent = titles[name] || name;
  document.getElementById('sidebar').classList.remove('mobile-open');
  if (name === 'overview') loadOverview();
  if (name === 'doctors') loadDoctors();
  if (name === 'appointments') loadAppointments();
  if (name === 'billing') loadBilling();
  if (name === 'admin') loadAdminDoctors();
  if (name === 'services') loadServices();
  if (name === 'profile') loadProfile();
  if (name === 'records') loadMedicalRecords();
  if (name === 'notifications') loadNotifications();
  if (name === 'analytics') loadAnalytics();
};

// Apply role-based navigation visibility.
const isAdminUser = String(user.role || '').toUpperCase() === 'ADMIN';
document.querySelectorAll('.admin-only').forEach(el => {
  el.style.display = isAdminUser ? 'flex' : 'none';
});
const adminLabel = document.getElementById('adminToolsLabel');
if (adminLabel) adminLabel.style.display = isAdminUser ? 'block' : 'none';

if (localStorage.getItem('medicareTheme') === 'dark') document.body.classList.add('dark-theme');
document.getElementById('topAvatar').textContent = user.fullName.charAt(0).toUpperCase();

/* ---------- Patient profile ---------- */
function loadProfile() {
  const profile = Auth.getUser() || {};
  const fullName = profile.fullName || 'Patient';
  const role = profile.role || 'PATIENT';
  const email = profile.email || 'Not provided by account';
  const setText = (id, value) => {
    const el = document.getElementById(id);
    if (el) el.textContent = value;
  };
  const avatar = document.getElementById('profileAvatar');
  if (avatar) avatar.textContent = fullName.charAt(0).toUpperCase();
  setText('profileFullName', fullName);
  setText('profileNameValue', fullName);
  setText('profileEmailValue', email);
  setText('profileRole', role.toLowerCase() + ' account');
  setText('profileRoleValue', role);
}


// ---------- Added MediCare services ----------
async function uploadMedicalRecord(){const input=document.getElementById('recordFile');if(!input?.files?.length){toast('Choose a file first.','error');return;}try{await Api.uploadRecord(input.files[0]);input.value='';toast('Medical record uploaded.','success');loadMedicalRecords();}catch(e){toast(e.message,'error');}}
async function loadMedicalRecords(){const box=document.getElementById('recordsBox');if(!box)return;box.textContent='Loading records…';try{const rows=await Api.myRecords();box.innerHTML=rows.length?`<table><thead><tr><th>File</th><th>Type</th><th>Size</th><th>Uploaded</th><th></th></tr></thead><tbody>${rows.map(r=>`<tr><td>${escapeHtml(r.originalName)}</td><td>${escapeHtml(r.contentType)}</td><td>${Math.ceil(r.sizeBytes/1024)} KB</td><td>${new Date(r.uploadedAt).toLocaleString()}</td><td><button class="btn btn-outline btn-sm" onclick="downloadMedicalRecord(${r.id}, '${escapeHtml(r.originalName)}')">Download</button> <button class="btn btn-danger btn-sm" onclick="removeMedicalRecord(${r.id})">Delete</button></td></tr>`).join('')}</tbody></table>`:'<p class="muted">No records uploaded yet.</p>';}catch(e){box.textContent=e.message;}}
async function removeMedicalRecord(id){if(!confirm('Delete this medical record?'))return;try{await Api.deleteRecord(id);loadMedicalRecords();}catch(e){toast(e.message,'error');}}
async function askMediCareAI() {
    const q = document.getElementById('aiQuestion').value;
    const out = document.getElementById('aiAnswer');

    out.textContent = 'Thinking...';

    try {
        const d = await Api.askAI(q);

        const answer = d?.candidates?.[0]?.content?.parts
            ?.map(part => part.text || '')
            .filter(Boolean)
            .join('\n');

        out.textContent = answer || 'No answer received from MediCare AI.';

    } catch (e) {
        out.textContent = e.message;
    }
}

async function explainMedicalReport() {
    const q = document.getElementById('reportText').value;
    const out = document.getElementById('reportAnswer');

    out.textContent = 'Reviewing report text...';

    try {
        const d = await Api.explainReport(q);

        const answer = d?.candidates?.[0]?.content?.parts
            ?.map(part => part.text || '')
            .filter(Boolean)
            .join('\n');

        out.textContent = answer || 'No explanation received.';

    } catch (e) {
        out.textContent = e.message;
    }
}
async function createMyQueueToken(){const department=document.getElementById('queueDepartment').value;const box=document.getElementById('queueBox');box.textContent='Generating…';try{const d=await Api.createQueueToken(department);box.innerHTML=`<h3>Queue token #${d.tokenNumber}</h3><p>${escapeHtml(d.department)} · ${escapeHtml(d.status)}</p>`;}catch(e){box.textContent=e.message;}}
async function loadNotifications(){const box=document.getElementById('notificationsBox');if(!box)return;box.textContent='Loading…';try{const d=await Api.notifications();box.innerHTML=`<p><b>${d.unread}</b> unread</p>`+(d.items.length?d.items.map(n=>`<article class="card" style="padding:14px;margin:10px 0"><b>${escapeHtml(n.title)}</b><p>${escapeHtml(n.message)}</p><small>${new Date(n.createdAt).toLocaleString()} · ${n.readFlag?'Read':'Unread'}</small>${n.readFlag?'':` <button class="btn btn-outline btn-sm" onclick="readNotification(${n.id})">Mark read</button>`}</article>`).join(''):'<p>No notifications yet.</p>');}catch(e){box.textContent=e.message;}}
async function readNotification(id){try{await Api.markNotificationRead(id);loadNotifications();}catch(e){toast(e.message,'error');}}
async function loadAnalytics(){const box=document.getElementById('analyticsBox');if(!box)return;box.textContent='Loading…';try{const d=await Api.analyticsSummary();box.innerHTML=`<h2>${d.eventsLast30Days}</h2><p>Events recorded in the last ${d.periodDays} days</p><table><thead><tr><th>Event type</th><th>Total</th></tr></thead><tbody>${d.byEventType.map(x=>`<tr><td>${escapeHtml(x.eventType)}</td><td>${x.total}</td></tr>`).join('')}</tbody></table><p class="muted">${escapeHtml(d.note)}</p>`;}catch(e){box.textContent=e.message;}}
function escapeHtml(v){return String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}

async function downloadMedicalRecord(id,name){try{await Api.downloadRecord(id,name);}catch(e){toast(e.message,'error');}}
