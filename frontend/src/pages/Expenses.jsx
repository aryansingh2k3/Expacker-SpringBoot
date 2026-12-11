import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import client, { getApiErrorMessage } from '../api/client';
import { Eye, Edit2, Trash2, Search, Filter, RotateCcw, AlertTriangle } from 'lucide-react';

const CATEGORIES = ['Food', 'Travel', 'Shopping', 'Bills', 'Entertainment', 'Other'];

export default function Expenses() {
  const [expenses, setExpenses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Filter States
  const [searchTerm, setSearchTerm] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  // Delete Modal State
  const [deleteId, setDeleteId] = useState(null);
  const [deleteTitle, setDeleteTitle] = useState('');

  const fetchFilteredExpenses = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      
      let url = '/expenses';
      
      // Determine backend API endpoint based on filter inputs
      if (startDate && endDate) {
        url = `/expenses/date-range?startDate=${encodeURIComponent(startDate)}&endDate=${encodeURIComponent(endDate)}`;
      } else if (selectedCategory) {
        url = `/expenses/category/${encodeURIComponent(selectedCategory)}`;
      }

      const response = await client.get(url);
      setExpenses(Array.isArray(response.data) ? response.data : []);
    } catch (err) {
      console.error(err);
      setError(getApiErrorMessage(err, 'Unable to fetch expenses. Please try again.'));
    } finally {
      setLoading(false);
    }
  }, [selectedCategory, startDate, endDate]);

  useEffect(() => {
    fetchFilteredExpenses();
  }, [fetchFilteredExpenses]);

  const handleClearFilters = () => {
    setSearchTerm('');
    setSelectedCategory('');
    setStartDate('');
    setEndDate('');
  };

  // Perform Delete Action
  const handleDeleteConfirm = async () => {
    if (!deleteId) return;
    try {
      await client.delete(`/expenses/${deleteId}`);
      // Refresh list
      fetchFilteredExpenses();
      setDeleteId(null);
      setDeleteTitle('');
    } catch (err) {
      console.error(err);
      alert(getApiErrorMessage(err, 'Failed to delete the expense. Please try again.'));
    }
  };

  // Client-side filtering logic for combined search + category (if dates are used)
  const filteredExpenses = expenses.filter((item) => {
    // If date range is active and category is selected, we filter category client-side
    // because the backend date-range API returns all categories.
    const matchesCategory =
      !startDate || !endDate || !selectedCategory
        ? true
        : (item.category || '').toLowerCase() === selectedCategory.toLowerCase();

    // Client-side Title Search filter
    const matchesSearch = (item.title || '').toLowerCase().includes(searchTerm.toLowerCase());

    return matchesCategory && matchesSearch;
  });

  const getCategoryBadgeClass = (category) => {
    switch (category) {
      case 'Food': return 'bg-rose-50 text-rose-700 border-rose-100';
      case 'Travel': return 'bg-sky-50 text-sky-700 border-sky-100';
      case 'Shopping': return 'bg-emerald-50 text-emerald-700 border-emerald-100';
      case 'Bills': return 'bg-amber-50 text-amber-700 border-amber-100';
      case 'Entertainment': return 'bg-purple-50 text-purple-700 border-purple-100';
      default: return 'bg-slate-50 text-slate-700 border-slate-100';
    }
  };

  const formatCurrency = (amount) => {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR'
    }).format(amount);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-900">Expenses</h2>
          <p className="text-slate-500 text-sm mt-1">Manage and track your expense items</p>
        </div>
        <Link 
          to="/add" 
          className="bg-indigo-600 hover:bg-indigo-700 text-white font-medium py-2.5 px-5 rounded-lg text-sm transition-all shadow-md shadow-indigo-600/20 w-fit"
        >
          + Add Expense
        </Link>
      </div>

      {/* Filters Card */}
      <div className="bg-white p-5 rounded-xl border border-slate-200 shadow-sm space-y-4">
        <div className="flex items-center space-x-2 text-slate-700 font-semibold border-b border-slate-100 pb-3">
          <Filter className="h-5 w-5 text-indigo-600" />
          <span>Filters & Search</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          {/* Search Box */}
          <div className="relative">
            <span className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
              <Search className="h-4 w-4 text-slate-400" />
            </span>
            <input
              type="text"
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Search by title..."
              className="w-full pl-9 pr-4 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-indigo-500 transition-colors"
            />
          </div>

          {/* Category Filter */}
          <div>
            <select
              value={selectedCategory}
              onChange={(e) => setSelectedCategory(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-indigo-500 transition-colors bg-white"
            >
              <option value="">All Categories</option>
              {CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>{cat}</option>
              ))}
            </select>
          </div>

          {/* Date Range Start */}
          <div className="flex items-center space-x-2">
            <span className="text-xs font-medium text-slate-400 w-10 shrink-0">From:</span>
            <input
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-indigo-500 transition-colors"
            />
          </div>

          {/* Date Range End */}
          <div className="flex items-center space-x-2">
            <span className="text-xs font-medium text-slate-400 w-6 shrink-0">To:</span>
            <input
              type="date"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:border-indigo-500 transition-colors"
            />
          </div>
        </div>

        {/* Action buttons for filters */}
        {(searchTerm || selectedCategory || startDate || endDate) && (
          <div className="flex justify-end pt-2">
            <button
              onClick={handleClearFilters}
              className="flex items-center space-x-2 text-xs font-semibold text-slate-500 hover:text-indigo-600 transition-colors py-1.5 px-3 rounded-lg hover:bg-slate-100"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              <span>Clear Active Filters</span>
            </button>
          </div>
        )}
      </div>

      {/* Expenses Table */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
        {loading ? (
          <div className="p-12 text-center text-slate-500">
            <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-indigo-600 mx-auto"></div>
            <p className="mt-3 text-sm">Fetching expenses...</p>
          </div>
        ) : error ? (
          <div className="p-12 text-center text-red-500">
            <p className="font-semibold">{error}</p>
            <button 
              onClick={fetchFilteredExpenses} 
              className="mt-3 bg-indigo-600 hover:bg-indigo-700 text-white font-medium py-2 px-4 rounded-lg text-sm transition-colors"
            >
              Retry
            </button>
          </div>
        ) : filteredExpenses.length === 0 ? (
          <div className="p-16 text-center text-slate-400">
            <p className="font-medium text-lg">No expenses found</p>
            <p className="text-sm mt-1">Try tweaking your search term or active filters.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50 border-b border-slate-200 text-xs font-semibold text-slate-500 uppercase tracking-wider">
                  <th className="px-6 py-4">Title</th>
                  <th className="px-6 py-4">Amount</th>
                  <th className="px-6 py-4">Category</th>
                  <th className="px-6 py-4">Date</th>
                  <th className="px-6 py-4">Description</th>
                  <th className="px-6 py-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {filteredExpenses.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50 transition-colors">
                    <td className="px-6 py-4 font-semibold text-slate-900">{item.title}</td>
                    <td className="px-6 py-4 font-bold text-slate-900">{formatCurrency(item.amount)}</td>
                    <td className="px-6 py-4">
                      <span className={`px-2.5 py-1 rounded-full border text-xs font-semibold ${getCategoryBadgeClass(item.category)}`}>
                        {item.category}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-slate-600">
                      {new Date(item.expenseDate).toLocaleDateString('en-IN', {
                        day: 'numeric',
                        month: 'short',
                        year: 'numeric'
                      })}
                    </td>
                    <td className="px-6 py-4 text-slate-400 max-w-xs truncate">{item.description || '-'}</td>
                    <td className="px-6 py-4 text-right space-x-1 whitespace-nowrap">
                      {/* View details */}
                      <Link
                        to={`/expenses/${item.id}`}
                        className="inline-flex items-center justify-center p-2 rounded-lg text-slate-500 hover:text-indigo-600 hover:bg-slate-100 transition-colors"
                        title="View Details"
                      >
                        <Eye className="h-4.5 w-4.5" />
                      </Link>

                      {/* Edit */}
                      <Link
                        to={`/edit/${item.id}`}
                        className="inline-flex items-center justify-center p-2 rounded-lg text-slate-500 hover:text-amber-600 hover:bg-slate-100 transition-colors"
                        title="Edit Expense"
                      >
                        <Edit2 className="h-4.5 w-4.5" />
                      </Link>

                      {/* Delete */}
                      <button
                        onClick={() => {
                          setDeleteId(item.id);
                          setDeleteTitle(item.title);
                        }}
                        className="inline-flex items-center justify-center p-2 rounded-lg text-slate-500 hover:text-red-600 hover:bg-slate-100 transition-colors"
                        title="Delete Expense"
                      >
                        <Trash2 className="h-4.5 w-4.5" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Delete Confirmation Modal */}
      {deleteId && (
        <div className="fixed inset-0 bg-slate-900/50 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl max-w-md w-full border border-slate-200 shadow-2xl p-6 space-y-6">
            <div className="flex items-center space-x-3 text-red-600">
              <AlertTriangle className="h-6 w-6 shrink-0" />
              <h3 className="text-lg font-bold text-slate-900">Delete Expense</h3>
            </div>
            
            <p className="text-slate-600 text-sm leading-relaxed">
              Are you sure you want to delete <span className="font-semibold text-slate-900">"{deleteTitle}"</span>? This action is permanent and cannot be undone.
            </p>

            <div className="flex items-center justify-end space-x-3">
              <button
                onClick={() => {
                  setDeleteId(null);
                  setDeleteTitle('');
                }}
                className="bg-slate-100 hover:bg-slate-200 text-slate-700 py-2 px-4 rounded-lg text-sm font-medium transition-colors"
              >
                Cancel
              </button>
              <button
                onClick={handleDeleteConfirm}
                className="bg-red-600 hover:bg-red-700 text-white py-2 px-4 rounded-lg text-sm font-medium transition-colors shadow-sm"
              >
                Delete Expense
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
