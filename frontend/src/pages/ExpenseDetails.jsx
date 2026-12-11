import React, { useState, useEffect, useCallback } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import client, { getApiErrorMessage } from '../api/client';
import { ArrowLeft, Edit2, Trash2, Calendar, Tag, Clock, FileText, AlertCircle } from 'lucide-react';

export default function ExpenseDetails() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [expense, setExpense] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [deleting, setDeleting] = useState(false);

  const fetchExpenseDetails = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      const response = await client.get(`/expenses/${id}`);
      setExpense(response.data);
    } catch (err) {
      console.error(err);
      setError(getApiErrorMessage(err, 'Unable to load expense details. Please try again.'));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    fetchExpenseDetails();
  }, [fetchExpenseDetails]);

  const handleDelete = async () => {
    if (!window.confirm('Are you sure you want to delete this expense?')) return;
    
    try {
      setDeleting(true);
      await client.delete(`/expenses/${id}`);
      navigate('/expenses');
    } catch (err) {
      console.error(err);
      alert(getApiErrorMessage(err, 'Failed to delete expense. Please try again.'));
      setDeleting(false);
    }
  };

  const formatCurrency = (amount) => {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR'
    }).format(amount);
  };

  const formatTimestamp = (timestamp) => {
    if (!timestamp) return 'N/A';
    return new Date(timestamp).toLocaleString('en-IN', {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  };

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center h-96">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-indigo-600"></div>
        <p className="mt-4 text-slate-500 font-medium">Loading details...</p>
      </div>
    );
  }

  if (error || !expense) {
    return (
      <div className="bg-red-50 border border-red-200 text-red-700 p-6 rounded-xl flex items-start space-x-3 max-w-2xl mx-auto mt-12">
        <AlertCircle className="h-6 w-6 text-red-500 shrink-0" />
        <div>
          <h3 className="font-bold text-lg">Error</h3>
          <p className="mt-1 text-sm">{error || 'Expense details could not be loaded.'}</p>
          <div className="mt-4 space-x-2">
            <Link to="/expenses" className="bg-slate-200 hover:bg-slate-300 text-slate-700 font-medium py-2 px-4 rounded-lg text-sm transition-colors inline-block">
              Back to Expenses
            </Link>
            <button 
              onClick={fetchExpenseDetails} 
              className="bg-indigo-600 hover:bg-indigo-700 text-white font-medium py-2 px-4 rounded-lg text-sm transition-colors"
            >
              Retry
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="max-w-2xl mx-auto space-y-6">
      <div className="flex items-center justify-between">
        <div className="flex items-center space-x-2">
          <Link to="/expenses" className="p-2 hover:bg-slate-100 rounded-lg text-slate-500 hover:text-slate-800 transition-colors">
            <ArrowLeft className="h-5 w-5" />
          </Link>
          <div>
            <h2 className="text-2xl font-bold text-slate-900">Expense Details</h2>
            <p className="text-slate-500 text-sm mt-1">Detailed transaction report</p>
          </div>
        </div>
        
        <div className="flex items-center space-x-2">
          <Link 
            to={`/edit/${expense.id}`}
            className="flex items-center space-x-1.5 border border-slate-200 hover:border-slate-300 bg-white hover:bg-slate-50 text-slate-700 font-semibold py-2 px-4 rounded-lg text-sm transition-all shadow-sm"
          >
            <Edit2 className="h-4 w-4" />
            <span>Edit</span>
          </Link>
          <button 
            onClick={handleDelete}
            disabled={deleting}
            className="flex items-center space-x-1.5 bg-red-50 hover:bg-red-100 text-red-600 font-semibold py-2 px-4 rounded-lg text-sm transition-all border border-red-100 disabled:opacity-50"
          >
            <Trash2 className="h-4 w-4" />
            <span>{deleting ? 'Deleting...' : 'Delete'}</span>
          </button>
        </div>
      </div>

      <div className="bg-white border border-slate-200 shadow-sm rounded-xl overflow-hidden divide-y divide-slate-100">
        {/* Header Block */}
        <div className="p-6 bg-slate-50/50 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="space-y-1">
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Title</span>
            <h3 className="text-xl font-bold text-slate-900">{expense.title}</h3>
          </div>
          <div className="space-y-1 sm:text-right">
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Amount</span>
            <div className="text-2xl font-extrabold text-indigo-600 flex items-center sm:justify-end">
              <span>{formatCurrency(expense.amount)}</span>
            </div>
          </div>
        </div>

        {/* Detailed Fields */}
        <div className="p-6 grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Category */}
          <div className="flex items-start space-x-3">
            <div className="p-2 bg-slate-100 rounded-lg text-slate-500 shrink-0">
              <Tag className="h-5 w-5" />
            </div>
            <div>
              <span className="block text-xs font-semibold text-slate-400 uppercase tracking-wider">Category</span>
              <span className="font-semibold text-slate-800 mt-1 block">{expense.category}</span>
            </div>
          </div>

          {/* Date */}
          <div className="flex items-start space-x-3">
            <div className="p-2 bg-slate-100 rounded-lg text-slate-500 shrink-0">
              <Calendar className="h-5 w-5" />
            </div>
            <div>
              <span className="block text-xs font-semibold text-slate-400 uppercase tracking-wider">Expense Date</span>
              <span className="font-semibold text-slate-800 mt-1 block">
                {new Date(expense.expenseDate).toLocaleDateString('en-IN', {
                  weekday: 'long',
                  day: 'numeric',
                  month: 'long',
                  year: 'numeric'
                })}
              </span>
            </div>
          </div>

          {/* Created At */}
          <div className="flex items-start space-x-3">
            <div className="p-2 bg-slate-100 rounded-lg text-slate-500 shrink-0">
              <Clock className="h-5 w-5" />
            </div>
            <div>
              <span className="block text-xs font-semibold text-slate-400 uppercase tracking-wider">Created At</span>
              <span className="font-medium text-slate-600 mt-1 block">{formatTimestamp(expense.createdAt)}</span>
            </div>
          </div>

          {/* Updated At */}
          <div className="flex items-start space-x-3">
            <div className="p-2 bg-slate-100 rounded-lg text-slate-500 shrink-0">
              <Clock className="h-5 w-5" />
            </div>
            <div>
              <span className="block text-xs font-semibold text-slate-400 uppercase tracking-wider">Last Updated At</span>
              <span className="font-medium text-slate-600 mt-1 block">{formatTimestamp(expense.updatedAt)}</span>
            </div>
          </div>
        </div>

        {/* Description Section */}
        <div className="p-6 space-y-2">
          <div className="flex items-center space-x-2 text-slate-500">
            <FileText className="h-4.5 w-4.5" />
            <span className="text-xs font-semibold uppercase tracking-wider">Description</span>
          </div>
          <p className="text-slate-600 text-sm leading-relaxed whitespace-pre-line bg-slate-50 p-4 rounded-lg border border-slate-100">
            {expense.description || 'No description provided for this transaction.'}
          </p>
        </div>
      </div>
    </div>
  );
}
