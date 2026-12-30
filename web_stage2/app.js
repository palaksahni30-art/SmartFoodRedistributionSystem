/**
 * Smart Food Redistribution Network - Frontend Logic (Stage 2)
 * Vanilla JavaScript (Zero Frameworks &bull; Zero External Dependencies)
 */

// Application State Cache
let appState = null;

// DOM Elements
const clockDisplay = document.getElementById('clock-display');
const clockRaw = document.getElementById('clock-raw');
const alertBanner = document.getElementById('alert-banner');

// Stats Elements
const statDonations = document.getElementById('stat-donations');
const statDelivered = document.getElementById('stat-delivered');
const statWasted = document.getElementById('stat-wasted');
const statActiveDeliveries = document.getElementById('stat-active-deliveries');

// Tab Badge Counts
const countDonations = document.getElementById('count-donations');
const countReceivers = document.getElementById('count-receivers');
const countVolunteers = document.getElementById('count-volunteers');
const countDeliveries = document.getElementById('count-deliveries');
const countDonors = document.getElementById('count-donors');
const countLog = document.getElementById('count-log');

// Table Bodies
const tableDonationsBody = document.getElementById('table-donations-body');
const tableReceiversBody = document.getElementById('table-receivers-body');
const tableVolunteersBody = document.getElementById('table-volunteers-body');
const tableDeliveriesBody = document.getElementById('table-deliveries-body');
const tableDonorsBody = document.getElementById('table-donors-body');
const fullEventLog = document.getElementById('full-event-log');
const recentEventsList = document.getElementById('recent-events-list');
const urgentDonationContent = document.getElementById('urgent-donation-content');

// Controls
const customAdvanceInput = document.getElementById('custom-advance-input');
const btnAdvanceCustom = document.getElementById('btn-advance-custom');
const btnAdvanceNext = document.getElementById('btn-advance-next');
const btnResetDemo = document.getElementById('btn-reset-demo');
const btnRefreshLog = document.getElementById('btn-refresh-log');

// ===================================================================
// Helper Utilities
// ===================================================================

function showAlert(message, type = 'info', autoDismiss = true) {
  alertBanner.className = `alert-banner alert-${type}`;
  alertBanner.innerHTML = `<span>${message}</span><button class="btn btn-sm" onclick="this.parentElement.classList.add('hidden')">&times;</button>`;
  alertBanner.classList.remove('hidden');

  if (autoDismiss) {
    setTimeout(() => {
      alertBanner.classList.add('hidden');
    }, 6000);
  }
}

function formatCountdown(expiryMinutes, currentMinutes) {
  const diff = expiryMinutes - currentMinutes;
  if (diff <= 0) {
    return { text: 'EXPIRED', class: 'countdown-critical', expired: true };
  }
  const hours = Math.floor(diff / 60);
  const mins = diff % 60;
  let text = `in `;
  if (hours > 0) text += `${hours}h `;
  text += `${mins}m`;

  let pillClass = 'countdown-ok';
  if (diff < 60) {
    pillClass = 'countdown-critical';
  } else if (diff < 180) {
    pillClass = 'countdown-warning';
  }

  return { text, class: pillClass, expired: false };
}

function getDonationStatusBadgeClass(status) {
  const s = (status || '').toUpperCase();
  if (s.includes('AVAILABLE')) return 'badge-status-available';
  if (s.includes('PARTIALLY')) return 'badge-status-partially-allocated';
  if (s.includes('FULLY')) return 'badge-status-fully-allocated';
  if (s.includes('WAITING')) return 'badge-status-waiting';
  if (s.includes('EXPIRED')) return 'badge-status-expired';
  return 'badge-info';
}

function getPriorityBadgeClass(priorityText) {
  const p = (priorityText || '').toLowerCase();
  if (p === 'emergency') return 'badge-priority-emergency';
  if (p === 'high') return 'badge-priority-high';
  return 'badge-priority-normal';
}

function getDeliveryStatusBadgeClass(status) {
  const s = (status || '').toUpperCase();
  if (s === 'DELIVERED') return 'badge-delivery-delivered';
  if (s === 'PICKED UP' || s === 'PICKED_UP') return 'badge-delivery-picked-up';
  return 'badge-delivery-assigned';
}

// ===================================================================
// API Communication
// ===================================================================

async function fetchState() {
  try {
    const res = await fetch('/api/state');
    if (!res.ok) {
      throw new Error(`Failed to load state: HTTP ${res.status}`);
    }
    appState = await res.json();
    renderState(appState);
  } catch (err) {
    console.error('fetchState error:', err);
    showAlert(`Error fetching simulation state: ${err.message}`, 'danger', false);
  }
}

async function fetchLog() {
  try {
    const res = await fetch('/api/log');
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    renderLog(data.log || []);
  } catch (err) {
    console.error('fetchLog error:', err);
  }
}

async function advanceSimulation(minutes) {
  try {
    const res = await fetch('/api/advance', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ minutes: parseInt(minutes, 10) })
    });
    const data = await res.json();
    if (!res.ok) {
      showAlert(data.error || 'Failed to advance simulation', 'danger');
      return;
    }

    if (data.events && data.events.length > 0) {
      showAlert(`Advanced ${minutes} mins. ${data.events.length} event(s) occurred:\n${data.events.join(' | ')}`, 'success');
    } else {
      showAlert(`Clock advanced by ${minutes} minutes to ${data.clock.text}`, 'success');
    }

    await fetchState();
    await fetchLog();
  } catch (err) {
    showAlert(`Error advancing clock: ${err.message}`, 'danger');
  }
}

async function advanceToNextEvent() {
  try {
    const res = await fetch('/api/advance-next-event', { method: 'POST' });
    const data = await res.json();
    if (!res.ok) {
      showAlert(data.error || 'No upcoming events scheduled', 'danger');
      return;
    }

    if (data.events && data.events.length > 0) {
      showAlert(`⚡ Jumped to ${data.clock.text}! Event: ${data.events.join('; ')}`, 'success');
    } else {
      showAlert(`Advanced to ${data.clock.text}`, 'info');
    }

    await fetchState();
    await fetchLog();
  } catch (err) {
    showAlert(`Error jumping to next event: ${err.message}`, 'danger');
  }
}

async function resetDemoData() {
  if (!confirm('Are you sure you want to reset simulation to initial demo data?')) {
    return;
  }
  try {
    const res = await fetch('/api/reset-demo', { method: 'POST' });
    const data = await res.json();
    if (!res.ok) {
      showAlert(data.error || 'Failed to reset demo data', 'danger');
      return;
    }
    showAlert('Demo data reset successfully to initial state.', 'success');
    await fetchState();
    await fetchLog();
  } catch (err) {
    showAlert(`Error resetting demo: ${err.message}`, 'danger');
  }
}

// ===================================================================
// Render UI
// ===================================================================

function renderState(state) {
  if (!state) return;

  const currentMinutes = state.clock?.minutes ?? 0;
  const currentFormatted = state.clock?.text ?? 'Day 1, 14:00';

  // 1. Clock
  clockDisplay.textContent = currentFormatted;
  clockRaw.textContent = `T = ${currentMinutes} mins`;

  // 2. Stats
  const stats = state.stats || {};
  statDonations.textContent = stats.totalDonations ?? 0;
  statDelivered.textContent = `${(stats.totalKgDelivered ?? 0).toFixed(1)} kg`;
  statWasted.textContent = `${(stats.totalKgWasted ?? 0).toFixed(1)} kg`;
  statActiveDeliveries.textContent = stats.activeDeliveries ?? 0;

  // 3. Tab Badge Counts
  const donations = state.donations || [];
  const receivers = state.receivers || [];
  const volunteers = state.volunteers || [];
  const deliveries = state.deliveries || [];
  const donors = state.donors || [];

  countDonations.textContent = donations.length;
  countReceivers.textContent = receivers.length;
  countVolunteers.textContent = volunteers.length;
  countDeliveries.textContent = deliveries.length;
  countDonors.textContent = donors.length;

  // Donor Lookup Map
  const donorMap = {};
  donors.forEach(d => {
    donorMap[d.donorID] = d.name;
  });

  // 4. Most Urgent Donation Card
  renderUrgentDonation(donations, currentMinutes, donorMap);

  // 5. Donations Table
  renderDonationsTable(donations, currentMinutes, donorMap);

  // 6. Receivers Table
  renderReceiversTable(receivers);

  // 7. Volunteers Table
  renderVolunteersTable(volunteers, currentMinutes);

  // 8. Deliveries Table
  renderDeliveriesTable(deliveries);

  // 9. Donors Table
  renderDonorsTable(donors);
}

function renderUrgentDonation(donations, currentMinutes, donorMap) {
  // Find urgent active donations (AVAILABLE or PARTIALLY ALLOCATED with remainingQty > 0)
  const activeDonations = donations
    .filter(d => (d.status === 'AVAILABLE' || d.status === 'PARTIALLY ALLOCATED') && d.remainingQty > 0)
    .sort((a, b) => a.expiryTime - b.expiryTime);

  if (activeDonations.length === 0) {
    urgentDonationContent.innerHTML = `
      <div class="urgent-item">
        <p class="text-muted">No active unallocated donations currently in the system.</p>
      </div>`;
    return;
  }

  const urgent = activeDonations[0];
  const cd = formatCountdown(urgent.expiryTime, currentMinutes);
  const donorName = donorMap[urgent.donorID] ? `${donorMap[urgent.donorID]} (${urgent.donorID})` : urgent.donorID;

  urgentDonationContent.innerHTML = `
    <div class="urgent-item">
      <div class="urgent-top-line">
        <div class="urgent-title">${urgent.foodType} &bull; ${urgent.remainingQty} kg</div>
        <div class="urgent-countdown">
          ⏳ ${cd.text}
        </div>
      </div>
      <div class="urgent-details-grid">
        <div class="urgent-detail-row">
          <span>Donation ID:</span>
          <span class="font-mono">${urgent.donationID}</span>
        </div>
        <div class="urgent-detail-row">
          <span>Donor:</span>
          <span>${donorName}</span>
        </div>
        <div class="urgent-detail-row">
          <span>Expiry At:</span>
          <span>${urgent.expiryTimeFormatted}</span>
        </div>
        <div class="urgent-detail-row">
          <span>Ready to Eat:</span>
          <span>${urgent.readyToEat ? '✅ Yes' : '❌ Needs Cooking'}</span>
        </div>
      </div>
    </div>`;
}

function renderDonationsTable(donations, currentMinutes, donorMap) {
  if (donations.length === 0) {
    tableDonationsBody.innerHTML = `<tr><td colspan="8" class="text-center text-muted">No food donations registered.</td></tr>`;
    return;
  }

  tableDonationsBody.innerHTML = donations.map(d => {
    const cd = formatCountdown(d.expiryTime, currentMinutes);
    const badgeClass = getDonationStatusBadgeClass(d.status);
    const donorDisplay = donorMap[d.donorID] ? `${donorMap[d.donorID]} <small class="text-muted">(${d.donorID})</small>` : d.donorID;

    return `
      <tr>
        <td class="font-mono">${d.donationID}</td>
        <td>${donorDisplay}</td>
        <td><strong>${d.foodType}</strong></td>
        <td>${d.totalQty.toFixed(1)}</td>
        <td><strong>${d.remainingQty.toFixed(1)}</strong></td>
        <td>
          ${d.expiryTimeFormatted}
          <span class="countdown-pill ${cd.class}">${cd.text}</span>
        </td>
        <td>${d.readyToEat ? '<span class="text-success">Yes</span>' : '<span class="text-muted">No</span>'}</td>
        <td><span class="badge ${badgeClass}">${d.status}</span></td>
      </tr>`;
  }).join('');
}

function renderReceiversTable(receivers) {
  if (receivers.length === 0) {
    tableReceiversBody.innerHTML = `<tr><td colspan="8" class="text-center text-muted">No receivers registered.</td></tr>`;
    return;
  }

  tableReceiversBody.innerHTML = receivers.map(r => {
    const pClass = getPriorityBadgeClass(r.needPriorityText);
    const progressPct = r.requiredQty > 0 ? Math.max(0, Math.min(100, Math.round(((r.requiredQty - r.remainingNeedQty) / r.requiredQty) * 100))) : 0;

    return `
      <tr>
        <td class="font-mono">${r.receiverID}</td>
        <td><strong>${r.name}</strong></td>
        <td><span class="badge badge-info">${r.receiverType}</span></td>
        <td><span class="font-mono">${r.locationId}</span></td>
        <td>${r.foodType}</td>
        <td>
          <strong>${r.remainingNeedQty.toFixed(1)}</strong> / ${r.requiredQty.toFixed(1)} kg
          <small class="text-muted">(${progressPct}% fulfilled)</small>
        </td>
        <td><span class="badge ${pClass}">${r.needPriorityText || 'Normal'}</span></td>
        <td>${r.phone}</td>
      </tr>`;
  }).join('');
}

function renderVolunteersTable(volunteers, currentMinutes) {
  if (volunteers.length === 0) {
    tableVolunteersBody.innerHTML = `<tr><td colspan="6" class="text-center text-muted">No volunteers registered.</td></tr>`;
    return;
  }

  tableVolunteersBody.innerHTML = volunteers.map(v => {
    const isAvail = v.isAvailable ?? (v.freeAt <= currentMinutes);
    const availBadge = isAvail
      ? `<span class="badge badge-available">Available</span>`
      : `<span class="badge badge-busy">Busy</span>`;

    return `
      <tr>
        <td class="font-mono">${v.volunteerID}</td>
        <td><strong>${v.name}</strong></td>
        <td>${v.phone}</td>
        <td><span class="font-mono">${v.currentLocation}</span></td>
        <td>${availBadge}</td>
        <td>${v.freeAtFormatted || 'Immediate'}</td>
      </tr>`;
  }).join('');
}

function renderDeliveriesTable(deliveries) {
  if (deliveries.length === 0) {
    tableDeliveriesBody.innerHTML = `<tr><td colspan="8" class="text-center text-muted">No deliveries created yet. Deliveries will appear when donations are allocated.</td></tr>`;
    return;
  }

  tableDeliveriesBody.innerHTML = deliveries.map(d => {
    const s = (d.status || '').toUpperCase();
    const badgeClass = getDeliveryStatusBadgeClass(s);

    // Timeline step statuses
    const isAssigned = true;
    const isPickedUp = (s === 'PICKED UP' || s === 'DELIVERED');
    const isDelivered = (s === 'DELIVERED');

    return `
      <tr>
        <td class="font-mono"><strong>${d.deliveryID}</strong></td>
        <td class="font-mono">${d.donationID}</td>
        <td class="font-mono">${d.receiverID}</td>
        <td class="font-mono">${d.volunteerID}</td>
        <td><strong>${d.qty.toFixed(1)} kg</strong></td>
        <td><span class="badge ${badgeClass}">${d.status}</span></td>
        <td>
          <div class="delivery-timeline">
            <span class="timeline-step ${isAssigned ? (isPickedUp ? 'completed' : 'active') : ''}">
              <span class="timeline-circle"></span> Assigned
            </span>
            <span class="timeline-bar ${isPickedUp ? 'completed' : ''}"></span>
            <span class="timeline-step ${isPickedUp ? (isDelivered ? 'completed' : 'active') : ''}">
              <span class="timeline-circle"></span> Picked Up
            </span>
            <span class="timeline-bar ${isDelivered ? 'completed' : ''}"></span>
            <span class="timeline-step ${isDelivered ? 'completed' : ''}">
              <span class="timeline-circle"></span> Delivered
            </span>
          </div>
        </td>
        <td>
          <small>
            Pickup: ${d.pickupTimeFormatted}<br>
            Complete: ${d.completionTimeFormatted}
          </small>
        </td>
      </tr>`;
  }).join('');
}

function renderDonorsTable(donors) {
  if (donors.length === 0) {
    tableDonorsBody.innerHTML = `<tr><td colspan="4" class="text-center text-muted">No donors registered.</td></tr>`;
    return;
  }

  tableDonorsBody.innerHTML = donors.map(d => `
    <tr>
      <td class="font-mono">${d.donorID}</td>
      <td><strong>${d.name}</strong></td>
      <td>${d.phone}</td>
      <td><span class="font-mono">${d.locationId}</span></td>
    </tr>
  `).join('');
}

function renderLog(logEntries) {
  countLog.textContent = logEntries.length;

  // 1. Dashboard Mini Feed (last 5)
  if (logEntries.length === 0) {
    recentEventsList.innerHTML = `<div class="text-muted">No events recorded yet.</div>`;
    fullEventLog.innerHTML = `<div class="text-muted">No events logged yet.</div>`;
    return;
  }

  const lastFive = logEntries.slice(-5).reverse();
  recentEventsList.innerHTML = lastFive.map(entry => {
    const parts = entry.split(' | ');
    const time = parts[0] || '';
    const msg = parts.slice(1).join(' | ');
    return `
      <div class="event-item-mini">
        <span class="event-time-badge">${time}</span>
        <span>${msg}</span>
      </div>`;
  }).join('');

  // 2. Full Event Log Tab
  const reversedLog = logEntries.slice().reverse();
  fullEventLog.innerHTML = reversedLog.map(entry => {
    const parts = entry.split(' | ');
    const time = parts[0] || '';
    const msg = parts.slice(1).join(' | ');

    let entryClass = '';
    if (msg.includes('EXPIRED') || msg.includes('expired')) {
      entryClass = 'log-expiry';
    } else if (msg.includes('delivered') || msg.includes('DELIVERED')) {
      entryClass = 'log-delivered';
    } else if (msg.includes('picked up') || msg.includes('PICKED UP')) {
      entryClass = 'log-pickup';
    }

    return `
      <div class="log-entry ${entryClass}">
        <span class="log-time">${time}</span>
        <span class="log-msg">${msg}</span>
      </div>`;
  }).join('');
}

// ===================================================================
// Event Listeners & Tab Switching
// ===================================================================

document.addEventListener('DOMContentLoaded', () => {
  // Tab Switching
  const tabButtons = document.querySelectorAll('.tab-btn');
  tabButtons.forEach(btn => {
    btn.addEventListener('click', () => {
      tabButtons.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const targetId = btn.getAttribute('data-tab');
      const targetPane = document.getElementById(targetId);
      if (targetPane) {
        targetPane.classList.add('active');
      }
    });
  });

  // Quick Advance Buttons (+15, +30, +60)
  document.querySelectorAll('.btn-advance-quick').forEach(btn => {
    btn.addEventListener('click', () => {
      const mins = parseInt(btn.getAttribute('data-minutes'), 10);
      if (mins > 0) advanceSimulation(mins);
    });
  });

  // Custom Advance
  btnAdvanceCustom.addEventListener('click', () => {
    const mins = parseInt(customAdvanceInput.value, 10);
    if (!mins || mins <= 0) {
      showAlert('Please enter a positive number of minutes.', 'danger');
      return;
    }
    advanceSimulation(mins);
  });

  // Jump to Next Event
  btnAdvanceNext.addEventListener('click', () => {
    advanceToNextEvent();
  });

  // Reset Demo Data
  btnResetDemo.addEventListener('click', () => {
    resetDemoData();
  });

  // Refresh Log
  btnRefreshLog.addEventListener('click', () => {
    fetchLog();
  });

  // Initial Load
  fetchState();
  fetchLog();
});
