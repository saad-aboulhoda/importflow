(() => {
  const job = document.getElementById('job');
  if (!job || !['PENDING', 'RUNNING'].includes(job.dataset.status)) return;
  const message = document.getElementById('poll-message');
  async function refresh() {
    try {
      const response = await fetch(`/api/imports/${job.dataset.id}`, { headers: { Accept: 'application/json' } });
      if (response.status === 401) { message.textContent = 'Session expired. Sign in again to see progress.'; return; }
      if (!response.ok) throw new Error('Status unavailable');
      const current = await response.json();
      for (const element of document.querySelectorAll('[data-field]')) {
        element.textContent = current[element.dataset.field] ?? '';
      }
      document.getElementById('failure').hidden = !current.failureSummary;
      if (['COMPLETED', 'FAILED'].includes(current.status)) { window.location.reload(); return; }
      message.textContent = 'Status refreshes automatically. Counts show committed records.';
    } catch (_) { message.textContent = 'Could not refresh status. Retrying shortly.'; }
    setTimeout(refresh, 2000);
  }
  setTimeout(refresh, 1000);
})();
