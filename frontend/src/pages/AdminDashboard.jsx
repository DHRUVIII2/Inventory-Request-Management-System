import { useCallback, useEffect, useMemo, useState } from 'react';
import { apiRequest } from '../api/client';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';

const INITIAL_ITEM_FORM = {
  name: '',
  category: '',
  availableQuantity: '0',
  unit: 'pcs',
  description: '',
};

export function AdminDashboard() {
  const { token } = useAuth();

  const [inventory, setInventory] = useState([]);
  const [requests, setRequests] = useState([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [itemForm, setItemForm] = useState(INITIAL_ITEM_FORM);
  const [editingItemId, setEditingItemId] = useState(null);
  const [savingItem, setSavingItem] = useState(false);

  const [remarksMap, setRemarksMap] = useState({});
  const [processingRequestId, setProcessingRequestId] = useState(null);

  const loadData = useCallback(async () => {
    setError('');
    try {
      const requestPath = statusFilter === 'ALL' ? '/requests' : `/requests?status=${statusFilter}`;
      const [itemsData, requestsData] = await Promise.all([
        apiRequest('/inventory', { token }),
        apiRequest(requestPath, { token }),
      ]);
      setInventory(itemsData);
      setRequests(requestsData);
    } catch (err) {
      setError(err.message || 'Failed to load admin dashboard');
    } finally {
      setLoading(false);
    }
  }, [token, statusFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredInventory = useMemo(() => {
    const q = search.trim().toLowerCase();
    return inventory.filter(
      (item) =>
        !q ||
        item.name.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q) ||
        (item.description && item.description.toLowerCase().includes(q))
    );
  }, [inventory, search]);

  const stats = useMemo(() => {
    const lowStock = inventory.filter((i) => i.availableQuantity <= 5).length;
    const pending = requests.filter((r) => r.status === 'PENDING').length;
    const approved = requests.filter((r) => r.status === 'APPROVED').length;
    const rejected = requests.filter((r) => r.status === 'REJECTED').length;
    return {
      totalItems: inventory.length,
      lowStock,
      pending,
      approved,
      rejected,
    };
  }, [inventory, requests]);

  function startEdit(item) {
    setEditingItemId(item.id);
    setItemForm({
      name: item.name,
      category: item.category,
      availableQuantity: String(item.availableQuantity),
      unit: item.unit || 'pcs',
      description: item.description || '',
    });
    setError('');
    setSuccess('');
  }

  function resetForm() {
    setEditingItemId(null);
    setItemForm(INITIAL_ITEM_FORM);
  }

  async function handleSaveItem(e) {
    e.preventDefault();
    setError('');
    setSuccess('');

    const qty = Number.parseInt(itemForm.availableQuantity, 10);
    if (!Number.isInteger(qty) || qty < 0) {
      setError('Available quantity must be 0 or greater.');
      return;
    }

    setSavingItem(true);
    try {
      const payload = {
        name: itemForm.name.trim(),
        category: itemForm.category.trim(),
        availableQuantity: qty,
        unit: itemForm.unit.trim() || 'pcs',
        description: itemForm.description.trim() || null,
      };

      if (editingItemId) {
        await apiRequest(`/inventory/${editingItemId}`, {
          method: 'PUT',
          token,
          body: payload,
        });
        setSuccess(`Updated inventory item "${payload.name}".`);
      } else {
        await apiRequest('/inventory', {
          method: 'POST',
          token,
          body: payload,
        });
        setSuccess(`Added inventory item "${payload.name}".`);
      }

      resetForm();
      await loadData();
    } catch (err) {
      setError(err.message || 'Failed to save inventory item');
    } finally {
      setSavingItem(false);
    }
  }

  async function handleDeleteItem(item) {
    setError('');
    setSuccess('');
    try {
      await apiRequest(`/inventory/${item.id}`, {
        method: 'DELETE',
        token,
      });
      if (editingItemId === item.id) {
        resetForm();
      }
      setSuccess(`Deleted "${item.name}".`);
      await loadData();
    } catch (err) {
      setError(err.message || 'Failed to delete item');
    }
  }

  async function handleReview(requestId, action) {
    setError('');
    setSuccess('');
    setProcessingRequestId(requestId);
    try {
      const remarks = (remarksMap[requestId] || '').trim();
      await apiRequest(`/requests/${requestId}/${action}`, {
        method: 'POST',
        token,
        body: { remarks: remarks || null },
      });
      setSuccess(`Request ${action === 'approve' ? 'approved and stock updated' : 'rejected'}.`);
      setRemarksMap((prev) => {
        const next = { ...prev };
        delete next[requestId];
        return next;
      });
      await loadData();
    } catch (err) {
      setError(err.message || `Failed to ${action} request`);
    } finally {
      setProcessingRequestId(null);
    }
  }

  return (
    <div className="app-shell">
      <Navbar />
      <main className="page-container">
        <div className="page-header">
          <div>
            <h1>Admin Fulfillment Dashboard</h1>
            <p>Manage inventory stock levels and approve or reject staff requests.</p>
          </div>
          <button type="button" className="btn btn-secondary" onClick={loadData} disabled={loading}>
            Refresh All
          </button>
        </div>

        <section className="stats-grid">
          <div className="stat-card">
            <span className="stat-label">Inventory Items</span>
            <strong className="stat-value">{stats.totalItems}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Low / Zero Stock</span>
            <strong className="stat-value text-amber">{stats.lowStock}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Pending Requests</span>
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
              <h2>Inventory Items</h2>
              <div className="toolbar">
                <input
                  type="search"
                  placeholder="Search inventory..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
              </div>
            </div>

            {loading ? (
              <p className="muted">Loading inventory...</p>
            ) : filteredInventory.length === 0 ? (
              <p className="muted">No inventory items yet. Add one using the form.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Item</th>
                      <th>Category</th>
                      <th>Stock</th>
                      <th>Actions</th>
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
                          <div className="action-row">
                            <button
                              type="button"
                              className="btn btn-small btn-secondary"
                              onClick={() => startEdit(item)}
                            >
                              Edit
                            </button>
                            <button
                              type="button"
                              className="btn btn-small btn-danger-outline"
                              onClick={() => handleDeleteItem(item)}
                            >
                              Delete
                            </button>
                          </div>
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
              <h2>{editingItemId ? 'Edit Inventory Item' : 'Add Inventory Item'}</h2>
              {editingItemId && (
                <button type="button" className="btn btn-small btn-secondary" onClick={resetForm}>
                  Cancel
                </button>
              )}
            </div>

            <form onSubmit={handleSaveItem} className="stack-form">
              <label className="field">
                <span>Item Name</span>
                <input
                  type="text"
                  required
                  maxLength={120}
                  placeholder="Dell Latitude 5440"
                  value={itemForm.name}
                  onChange={(e) => setItemForm({ ...itemForm, name: e.target.value })}
                />
              </label>

              <label className="field">
                <span>Category</span>
                <input
                  type="text"
                  required
                  maxLength={80}
                  placeholder="Laptops / Furniture / Stationery"
                  value={itemForm.category}
                  onChange={(e) => setItemForm({ ...itemForm, category: e.target.value })}
                />
              </label>

              <div className="two-col">
                <label className="field">
                  <span>Available Quantity</span>
                  <input
                    type="number"
                    min={0}
                    required
                    value={itemForm.availableQuantity}
                    onChange={(e) => setItemForm({ ...itemForm, availableQuantity: e.target.value })}
                  />
                </label>

                <label className="field">
                  <span>Unit</span>
                  <input
                    type="text"
                    maxLength={30}
                    placeholder="pcs, boxes, reams"
                    value={itemForm.unit}
                    onChange={(e) => setItemForm({ ...itemForm, unit: e.target.value })}
                  />
                </label>
              </div>

              <label className="field">
                <span>Description</span>
                <textarea
                  rows={2}
                  maxLength={500}
                  placeholder="Optional specifications or notes"
                  value={itemForm.description}
                  onChange={(e) => setItemForm({ ...itemForm, description: e.target.value })}
                />
              </label>

              <button type="submit" className="btn btn-primary btn-full" disabled={savingItem}>
                {savingItem ? 'Saving...' : editingItemId ? 'Update Item' : 'Create Item'}
              </button>
            </form>
          </section>
        </div>

        <section className="card section-gap">
          <div className="card-header">
            <h2>All Inventory Requests</h2>
            <div className="filter-pills">
              {['ALL', 'PENDING', 'APPROVED', 'REJECTED'].map((status) => (
                <button
                  key={status}
                  type="button"
                  className={`pill-btn ${statusFilter === status ? 'active' : ''}`}
                  onClick={() => setStatusFilter(status)}
                >
                  {status}
                </button>
              ))}
            </div>
          </div>

          {loading ? (
            <p className="muted">Loading requests...</p>
          ) : requests.length === 0 ? (
            <p className="muted">No inventory requests match the selected filter.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Staff</th>
                    <th>Item</th>
                    <th>Requested</th>
                    <th>Live Stock</th>
                    <th>Purpose</th>
                    <th>Status</th>
                    <th>Remarks / Decision</th>
                  </tr>
                </thead>
                <tbody>
                  {requests.map((req) => {
                    const isPending = req.status === 'PENDING';
                    const isBusy = processingRequestId === req.id;
                    return (
                      <tr key={req.id}>
                        <td>
                          <div className="cell-title">{req.staffName}</div>
                          <div className="cell-sub">{req.staffEmail}</div>
                        </td>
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
                        <td>
                          {isPending ? (
                            <div className="review-cell">
                              <input
                                type="text"
                                placeholder="Optional remarks..."
                                maxLength={500}
                                value={remarksMap[req.id] || ''}
                                onChange={(e) =>
                                  setRemarksMap((prev) => ({ ...prev, [req.id]: e.target.value }))
                                }
                              />
                              <div className="action-row">
                                <button
                                  type="button"
                                  className="btn btn-small btn-approve"
                                  disabled={isBusy}
                                  onClick={() => handleReview(req.id, 'approve')}
                                >
                                  Approve
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-small btn-reject"
                                  disabled={isBusy}
                                  onClick={() => handleReview(req.id, 'reject')}
                                >
                                  Reject
                                </button>
                              </div>
                            </div>
                          ) : (
                            <div>
                              <div>{req.adminRemarks || '—'}</div>
                              {req.reviewedByName && (
                                <div className="cell-sub">By {req.reviewedByName}</div>
                              )}
                            </div>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
