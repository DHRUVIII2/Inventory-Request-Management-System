import { useCallback, useEffect, useMemo, useState } from 'react';
import { apiRequest } from '../api/client';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';

export function StaffDashboard() {
  const { token } = useAuth();

  const [inventory, setInventory] = useState([]);
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');

  const [selectedItemId, setSelectedItemId] = useState('');
  const [requestedQuantity, setRequestedQuantity] = useState('1');
  const [purpose, setPurpose] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setError('');
    try {
      const [itemsData, myRequestsData] = await Promise.all([
        apiRequest('/inventory', { token }),
        apiRequest('/requests/my', { token }),
      ]);
      setInventory(itemsData);
      setRequests(myRequestsData);
      setSelectedItemId((prev) => {
        if (prev && itemsData.some((item) => item.id === prev)) {
          return prev;
        }
        const firstAvailable = itemsData.find((item) => item.availableQuantity > 0) || itemsData[0];
        return firstAvailable ? firstAvailable.id : '';
      });
    } catch (err) {
      setError(err.message || 'Failed to load dashboard data');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const categories = useMemo(() => {
    const unique = new Set(inventory.map((item) => item.category).filter(Boolean));
    return ['ALL', ...Array.from(unique).sort()];
  }, [inventory]);

  const filteredInventory = useMemo(() => {
    const q = search.trim().toLowerCase();
    return inventory.filter((item) => {
      const matchesCategory = categoryFilter === 'ALL' || item.category === categoryFilter;
      const matchesQuery =
        !q ||
        item.name.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q) ||
        (item.description && item.description.toLowerCase().includes(q));
      return matchesCategory && matchesQuery;
    });
  }, [inventory, search, categoryFilter]);

  const selectedItem = useMemo(
    () => inventory.find((item) => item.id === selectedItemId) || null,
    [inventory, selectedItemId]
  );

  const parsedQuantity = Number.parseInt(requestedQuantity, 10);
  const exceedsStock =
    Boolean(selectedItem) &&
    Number.isInteger(parsedQuantity) &&
    parsedQuantity > selectedItem.availableQuantity;

  const stats = useMemo(() => {
    const pending = requests.filter((r) => r.status === 'PENDING').length;
    const approved = requests.filter((r) => r.status === 'APPROVED').length;
    const rejected = requests.filter((r) => r.status === 'REJECTED').length;
    return {
      availableItems: inventory.filter((i) => i.availableQuantity > 0).length,
      totalRequests: requests.length,
      pending,
      approved,
      rejected,
    };
  }, [inventory, requests]);

  async function handleSubmitRequest(e) {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (!selectedItemId) {
      setError('Please select an inventory item.');
      return;
    }
    if (!Number.isInteger(parsedQuantity) || parsedQuantity < 1) {
      setError('Requested quantity must be at least 1.');
      return;
    }

    setSubmitting(true);
    try {
      await apiRequest('/requests', {
        method: 'POST',
        token,
        body: {
          itemId: selectedItemId,
          requestedQuantity: parsedQuantity,
          purpose: purpose.trim() || null,
        },
      });
      setSuccess('Inventory request submitted with status PENDING.');
      setRequestedQuantity('1');
      setPurpose('');
      await loadData();
    } catch (err) {
      setError(err.message || 'Could not submit inventory request');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="app-shell">
      <Navbar />
      <main className="page-container">
        <div className="page-header">
          <div>
            <h1>Staff Inventory Portal</h1>
            <p>Browse real-time stock, submit inventory requests, and track approval status.</p>
          </div>
          <button type="button" className="btn btn-secondary" onClick={loadData} disabled={loading}>
            Refresh Stock
          </button>
        </div>

        <section className="stats-grid">
          <div className="stat-card">
            <span className="stat-label">In-Stock Items</span>
            <strong className="stat-value">{stats.availableItems}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">My Requests</span>
            <strong className="stat-value">{stats.totalRequests}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Pending</span>
            <strong className="stat-value text-amber">{stats.pending}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Approved</span>
            <strong className="stat-value text-green">{stats.approved}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Rejected</span>
            <strong className="stat-value text-red">{stats.rejected}</strong>
          </div>
        </section>

        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}
        {success && (
          <div className="alert alert-success" role="status">
            {success}
          </div>
        )}

        <div className="dashboard-grid">
          <section className="card">
            <div className="card-header">
              <h2>Available Inventory</h2>
              <div className="toolbar">
                <input
                  type="search"
                  placeholder="Search items..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
                <select value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)}>
                  {categories.map((cat) => (
                    <option key={cat} value={cat}>
                      {cat === 'ALL' ? 'All Categories' : cat}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {loading ? (
              <p className="muted">Loading inventory...</p>
            ) : filteredInventory.length === 0 ? (
              <p className="muted">No inventory items found.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Item</th>
                      <th>Category</th>
                      <th>Available</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredInventory.map((item) => (
                      <tr key={item.id}>
                        <td>
                          <div className="cell-title">{item.name}</div>
                          {item.description && <div className="cell-sub">{item.description}</div>}
                        </td>
                        <td>
                          <span className="chip">{item.category}</span>
                        </td>
                        <td>
                          <span
                            className={`stock-badge ${
                              item.availableQuantity === 0
                                ? 'stock-empty'
                                : item.availableQuantity <= 5
                                  ? 'stock-low'
                                  : 'stock-ok'
                            }`}
                          >
                            {item.availableQuantity} {item.unit}
                          </span>
                        </td>
                        <td>
                          <button
                            type="button"
                            className="btn btn-small btn-secondary"
                            disabled={item.availableQuantity === 0}
                            onClick={() => {
                              setSelectedItemId(item.id);
                              setError('');
                              setSuccess('');
                            }}
                          >
                            {item.availableQuantity === 0 ? 'Out of Stock' : 'Select'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="card">
            <div className="card-header">
              <h2>Submit Inventory Request</h2>
            </div>

            <form onSubmit={handleSubmitRequest} className="stack-form">
              <label className="field">
                <span>Inventory Item</span>
                <select
                  required
                  value={selectedItemId}
                  onChange={(e) => setSelectedItemId(e.target.value)}
                >
                  <option value="" disabled>
                    Select an item
                  </option>
                  {inventory.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} (Available: {item.availableQuantity} {item.unit})
                    </option>
                  ))}
                </select>
              </label>

              {selectedItem && (
                <div className="info-box">
                  Current Stock:{' '}
                  <strong>
                    {selectedItem.availableQuantity} {selectedItem.unit}
                  </strong>{' '}
                  · Category: <strong>{selectedItem.category}</strong>
                </div>
              )}

              <label className="field">
                <span>Requested Quantity</span>
                <input
                  type="number"
                  min={1}
                  required
                  value={requestedQuantity}
                  onChange={(e) => setRequestedQuantity(e.target.value)}
                />
                {exceedsStock && (
                  <small className="field-warning" role="alert">
                    Client guard: {parsedQuantity} exceeds available stock ({selectedItem.availableQuantity}{' '}
                    {selectedItem.unit}). Backend validation rejects requests above available stock.
                  </small>
                )}
              </label>

              <label className="field">
                <span>Purpose / Notes</span>
                <textarea
                  rows={3}
                  maxLength={500}
                  placeholder="Optional reason or department usage"
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value)}
                />
              </label>

              <button
                type="submit"
                className="btn btn-primary btn-full"
                disabled={submitting || inventory.length === 0}
              >
                {submitting ? 'Submitting...' : 'Submit Request'}
              </button>
            </form>
          </section>
        </div>

        <section className="card section-gap">
          <div className="card-header">
            <h2>My Request History</h2>
          </div>

          {loading ? (
            <p className="muted">Loading your requests...</p>
          ) : requests.length === 0 ? (
            <p className="muted">You have not submitted any inventory requests yet.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Item</th>
                    <th>Requested</th>
                    <th>Live Stock</th>
                    <th>Purpose</th>
                    <th>Status</th>
                    <th>Admin Remarks</th>
                    <th>Submitted</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map((req) => (
                    <tr key={req.id}>
                      <td>
                        <div className="cell-title">{req.itemName}</div>
                        <div className="cell-sub">{req.itemCategory}</div>
                      </td>
                      <td>
                        <strong>{req.requestedQuantity}</strong> {req.itemUnit}
                      </td>
                      <td>
                        {req.currentAvailableQuantity ?? '—'} {req.itemUnit}
                      </td>
                      <td>{req.purpose || '—'}</td>
                      <td>
                        <span className={`status-badge status-${req.status.toLowerCase()}`}>
                          {req.status}
                        </span>
                      </td>
                      <td>{req.adminRemarks || '—'}</td>
                      <td>{req.createdAt ? new Date(req.createdAt).toLocaleString() : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
