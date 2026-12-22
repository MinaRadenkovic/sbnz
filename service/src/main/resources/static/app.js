const form = document.querySelector('#transactionForm');
const rows = document.querySelector('#transactionRows');
const toast = document.querySelector('#toast');

const dateInput = document.querySelector('#date');
const now = new Date();
now.setMinutes(now.getMinutes() - now.getTimezoneOffset());
dateInput.value = now.toISOString().slice(0, 16);

function formatMoney(value) {
  return new Intl.NumberFormat('sr-RS', { style: 'currency', currency: 'RSD', maximumFractionDigits: 2 }).format(value || 0);
}

function showToast(message) {
  toast.textContent = message;
  toast.classList.add('show');
  setTimeout(() => toast.classList.remove('show'), 2600);
}

function escapeHtml(value) {
  if (value == null) return '';
  return String(value).replace(/[&<>'"]/g, char => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', "'":'&#39;', '"':'&quot;' }[char]));
}

function render(response) {
  const summary = response.summary || {};
  document.querySelector('#totalIncome').textContent = formatMoney(summary.totalIncome);
  document.querySelector('#totalExpense').textContent = formatMoney(summary.totalExpense);
  document.querySelector('#financialState').textContent = summary.financialState || 'neutralno';
  document.querySelector('#financialResult').textContent = formatMoney(summary.result);

  const balancesContainer = document.querySelector('#categoryBalances');
  const entries = Object.entries(summary.categoryBalances || {});
  balancesContainer.innerHTML = entries.length
    ? entries.sort((a, b) => a[0].localeCompare(b[0]))
        .map(([cat, val]) => `<span class="chip"><strong>${escapeHtml(cat)}:</strong> ${formatMoney(val)}</span>`).join('')
    : '<span class="chip muted">Nema kategorizovanih transakcija.</span>';

  const summaryWarnings = document.querySelector('#summaryWarnings');
  summaryWarnings.innerHTML = summary.warnings?.length
    ? summary.warnings.map(w => `<p class="warning-item">${escapeHtml(w)}</p>`).join('')
    : '<p>Nema detektovanih CEP rizika na nivou agregacije.</p>';

  const transactions = response.transactions || [];
  if (!transactions.length) {
    rows.innerHTML = '<tr><td colspan="7" class="empty">Još nema obrađenih transakcija.</td></tr>';
    return;
  }

  rows.innerHTML = transactions.map(t => {
    const explanations = [...(t.explanations || []), ...(t.warnings || [])];
    const detail = explanations.length
      ? `<ul>${explanations.map(item => `<li>${escapeHtml(item)}</li>`).join('')}</ul>`
      : '<span>Pravila su obrađena bez dodatnog objašnjenja.</span>';
    return `<tr>
      <td><strong>${escapeHtml(t.type)}</strong>${t.description ? `<div class="sub">${escapeHtml(t.description)}</div>` : ''}<div class="sub">${escapeHtml(t.paymentMethod || '')}${t.pdv ? ' · PDV: da' : ' · PDV: ne'}</div></td>
      <td>${t.amount != null ? formatMoney(t.amount) : '—'}</td>
      <td>${escapeHtml(t.category || '—')}</td>
      <td>${escapeHtml(t.journalDebit || '—')}</td>
      <td>${escapeHtml(t.journalCredit || '—')}</td>
      <td><span class="badge ${t.valid ? 'valid' : 'invalid'}">${t.valid ? 'Ispravna' : 'Neispravna'}</span></td>
      <td class="detail">${t.error ? `<strong>${escapeHtml(t.error)}</strong>` : ''}${detail}</td>
    </tr>`;
  }).join('');
}

async function loadInitialState() {
  try {
    const response = await fetch('/api/state');
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    render(await response.json());
  } catch (error) {
    showToast('Greška pri učitavanju baze: ' + error.message);
  }
}

form.addEventListener('submit', async event => {
  event.preventDefault();
  const amountRaw = document.querySelector('#amount').value;
  const amount = amountRaw === '' ? null : Number(amountRaw);
  const dateValue = document.querySelector('#date').value;
  const transaction = {
    type: document.querySelector('#type').value,
    amount,
    date: dateValue ? new Date(dateValue).toISOString() : null,
    paymentMethod: document.querySelector('#paymentMethod').value,
    pdv: document.querySelector('#pdv').value === 'true',
    category: document.querySelector('#category').value.trim() || null,
    description: document.querySelector('#description').value.trim()
  };

  try {
    const response = await fetch('/api/transactions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(transaction)
    });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    render(await response.json());
    showToast('Transakcija je obrađena i sačuvana');
  } catch (error) {
    showToast('Greška pri obradi: ' + error.message);
  }
});

document.querySelector('#resetButton').addEventListener('click', async () => {
  try {
    const response = await fetch('/api/transactions/reset', { method: 'POST' });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    render(await response.json());
    showToast('Početna baza je vraćena');
  } catch (error) {
    showToast('Greška: ' + error.message);
  }
});

document.querySelector('#clearButton').addEventListener('click', async () => {
  try {
    const response = await fetch('/api/transactions', { method: 'DELETE' });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    render(await response.json());
    showToast('Istorija je obrisana');
  } catch (error) {
    showToast('Greška: ' + error.message);
  }
});

loadInitialState();
