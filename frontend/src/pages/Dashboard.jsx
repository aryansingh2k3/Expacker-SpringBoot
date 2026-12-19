import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import client, { getApiErrorMessage } from '../api/client';
import { IndianRupee, ArrowUpRight, TrendingDown, ClipboardList, AlertCircle, Calendar, PenTool, X, Sparkles } from 'lucide-react';
import AiAssistantDrawer from '../components/ai/AiAssistantDrawer';

export default function Dashboard() {
  const [expenses, setExpenses] = useState([]);
  const [budget, setBudget] = useState({
    monthlyLimit: 0,
    currentMonthExpense: 0,
    remainingBudget: 0,
    percentageUsed: 0,
    exceeded: false
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Modal State
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [inputLimit, setInputLimit] = useState('');
  const [validationError, setValidationError] = useState('');
  const [saving, setSaving] = useState(false);
  const [isAiOpen, setIsAiOpen] = useState(false);

  const fetchData = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      // Fetch expenses and budget status concurrently
      const [expensesRes, budgetRes] = await Promise.all([
        client.get('/expenses'),
        client.get('/budget')
      ]);
      setExpenses(Array.isArray(expensesRes.data) ? expensesRes.data : []);
      if (budgetRes.data && typeof budgetRes.data === 'object') {
        setBudget(budgetRes.data);
      }
    } catch (err) {
      console.error(err);
      setError(getApiErrorMessage(err, 'Unable to load dashboard data. Please try again.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  // Pre-fill modal field when opened
  const handleOpenModal = () => {
    setInputLimit(budget.monthlyLimit > 0 ? String(budget.monthlyLimit) : '');
    setValidationError('');
    setIsModalOpen(true);
  };

  const handleSaveBudget = async (e) => {
    e.preventDefault();
    setValidationError('');

    if (!inputLimit) {
      setValidationError('Monthly limit is required');
      return;
    }

    const numericLimit = Number(inputLimit);
    if (isNaN(numericLimit) || numericLimit <= 0) {
      setValidationError('Monthly limit must be a positive number greater than zero');
      return;
    }

    try {
      setSaving(true);
      
      const payload = { monthlyLimit: numericLimit };
      // Determine if we should perform a POST (create) or PUT (update)
      const isNewBudget = Number(budget.monthlyLimit) === 0;
      
      let response;
      if (isNewBudget) {
        response = await client.post('/budget', payload);
      } else {
        response = await client.put('/budget', payload);
      }

      setBudget(response.data);
      setIsModalOpen(false);
    } catch (err) {
      console.error(err);
      setValidationError(getApiErrorMessage(err, 'Failed to save budget limit. Please try again.'));
    } finally {
      setSaving(false);
    }
  };

  // Calculations for Stat Cards
  const totalExpenses = expenses.reduce((sum, item) => sum + Number(item.amount), 0);

  // This month's expenses (Calculated locally for the stat card)
  const getThisMonthExpenses = () => {
    const today = new Date();
    const currentYear = today.getFullYear();
    const currentMonth = today.getMonth(); // 0-indexed

    return expenses.filter(item => {
      if (!item.expenseDate) return false;
      const [year, month] = item.expenseDate.split('-').map(Number);
      return year === currentYear && (month - 1) === currentMonth;
    }).reduce((sum, item) => sum + Number(item.amount), 0);
  };

  const thisMonthExpenses = getThisMonthExpenses();
  const totalTransactions = expenses.length;
  const highestExpense = expenses.length > 0 
    ? Math.max(...expenses.map(item => Number(item.amount))) 
    : 0;

  const recentExpenses = expenses.slice(0, 5);

  const formatCurrency = (amount) => {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      maximumFractionDigits: 2
    }).format(amount);
  };

  if (loading) {
    return (
      <div className="flex flex-col items-center justify-center h-96">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-indigo-600"></div>
        <p className="mt-4 text-slate-500 font-medium">Loading dashboard...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="bg-red-50 border border-red-200 text-red-700 p-6 rounded-xl flex items-start space-x-3 max-w-2xl mx-auto mt-12">
        <AlertCircle className="h-6 w-6 text-red-500 shrink-0" />
        <div>
          <h3 className="font-bold text-lg">Backend Error</h3>
          <p className="mt-1 text-sm">{error}</p>
          <button 
            onClick={fetchData} 
            className="mt-4 bg-red-600 hover:bg-red-700 text-white font-medium py-2 px-4 rounded-lg text-sm transition-colors"
          >
            Retry Connection
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-slate-900">Dashboard</h2>
          <p className="text-slate-500 text-sm mt-1">Overview of your financial tracker</p>
        </div>
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setIsAiOpen(true)}
            className="bg-gradient-to-r from-violet-600 to-purple-600 hover:from-violet-700 hover:to-purple-700 text-white font-semibold py-2.5 px-4 rounded-lg text-sm transition-all shadow-md shadow-violet-600/25 flex items-center space-x-2"
          >
            <Sparkles className="h-4 w-4" />
            <span>Expacker AI</span>
          </button>
          <Link 
            to="/add" 
            className="bg-indigo-600 hover:bg-indigo-700 text-white font-medium py-2.5 px-5 rounded-lg text-sm transition-all shadow-md shadow-indigo-600/20"
          >
            + Add Expense
          </Link>
        </div>
      </div>

      {/* Cards Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        {/* Card 1: Total Expenses */}
        <div className="bg-white p-6 rounded-xl border border-slate-200 shadow-sm flex items-center justify-between">
          <div>
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Total Expenses</span>
            <h3 className="text-2xl font-bold text-slate-900 mt-2">{formatCurrency(totalExpenses)}</h3>
          </div>
          <div className="p-3 bg-indigo-50 rounded-lg text-indigo-600">
            <IndianRupee className="h-6 w-6" />
          </div>
        </div>

        {/* Card 2: This Month's Expenses */}
        <div className="bg-white p-6 rounded-xl border border-slate-200 shadow-sm flex items-center justify-between">
          <div>
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">This Month</span>
            <h3 className="text-2xl font-bold text-slate-900 mt-2">{formatCurrency(thisMonthExpenses)}</h3>
          </div>
          <div className="p-3 bg-emerald-50 rounded-lg text-emerald-600">
            <Calendar className="h-6 w-6" />
          </div>
        </div>

        {/* Card 3: Total Transactions */}
        <div className="bg-white p-6 rounded-xl border border-slate-200 shadow-sm flex items-center justify-between">
          <div>
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Total Transactions</span>
            <h3 className="text-2xl font-bold text-slate-900 mt-2">{totalTransactions}</h3>
          </div>
          <div className="p-3 bg-purple-50 rounded-lg text-purple-600">
            <ClipboardList className="h-6 w-6" />
          </div>
        </div>

        {/* Card 4: Highest Expense */}
        <div className="bg-white p-6 rounded-xl border border-slate-200 shadow-sm flex items-center justify-between">
          <div>
            <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Highest Expense</span>
            <h3 className="text-2xl font-bold text-slate-900 mt-2">{formatCurrency(highestExpense)}</h3>
          </div>
          <div className="p-3 bg-amber-50 rounded-lg text-amber-600">
            <TrendingDown className="h-6 w-6" />
          </div>
        </div>
      </div>

      {/* Two Column Layout: Recent Expenses & Budget Status */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        
        {/* Column 1 & 2: Recent Expenses List */}
        <div className="lg:col-span-2 bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="p-6 border-b border-slate-200 flex items-center justify-between">
            <h3 className="text-lg font-bold text-slate-900">Recent Expenses</h3>
            <Link to="/expenses" className="text-indigo-600 hover:text-indigo-700 text-sm font-semibold flex items-center space-x-1">
              <span>View All</span>
              <ArrowUpRight className="h-4 w-4" />
            </Link>
          </div>
          
          {recentExpenses.length === 0 ? (
            <div className="p-12 text-center text-slate-400">
              <ClipboardList className="h-12 w-12 mx-auto text-slate-300 mb-3" />
              <p className="font-medium">No expenses recorded yet.</p>
              <p className="text-sm mt-1">Get started by adding a new expense entry.</p>
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {recentExpenses.map((item) => (
                <div key={item.id} className="p-6 hover:bg-slate-50 transition-colors flex items-center justify-between">
                  <div className="space-y-1">
                    <h4 className="font-semibold text-slate-900">{item.title}</h4>
                    <div className="flex items-center space-x-2 text-xs text-slate-500">
                      <span className="bg-slate-100 text-slate-700 px-2 py-0.5 rounded-full font-medium">{item.category}</span>
                      <span>•</span>
                      <span>{new Date(item.expenseDate).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</span>
                    </div>
                  </div>
                  <div className="flex items-center space-x-4">
                    <span className="font-bold text-slate-900 text-lg">{formatCurrency(item.amount)}</span>
                    <Link 
                      to={`/expenses/${item.id}`}
                      className="text-indigo-600 hover:text-indigo-800 text-sm font-medium border border-indigo-200 hover:border-indigo-300 rounded px-3 py-1.5 transition-colors"
                    >
                      Details
                    </Link>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Column 3: Budget Status Card */}
        <div className="lg:col-span-1 bg-white rounded-xl border border-slate-200 shadow-sm p-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-lg font-bold text-slate-900">Monthly Budget</h3>
              {budget.exceeded && (
                <span className="bg-red-50 text-red-700 border border-red-100 px-2.5 py-0.5 rounded-full text-xs font-bold animate-pulse">
                  Budget Exceeded
                </span>
              )}
            </div>

            <div className="mt-6 space-y-5">
              {/* Configured Budget Limit */}
              <div>
                <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Monthly Limit</span>
                <span className="text-2xl font-extrabold text-slate-900 mt-1 block">
                  {Number(budget.monthlyLimit) > 0 ? formatCurrency(budget.monthlyLimit) : '₹0.00'}
                </span>
              </div>

              {/* Spent & Remaining metrics */}
              <div className="grid grid-cols-2 gap-4 bg-slate-50 p-4 rounded-lg border border-slate-100">
                <div>
                  <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Spent</span>
                  <span className="text-base font-bold text-slate-800 mt-1 block">{formatCurrency(budget.currentMonthExpense)}</span>
                </div>
                <div>
                  <span className="text-xs text-slate-400 font-semibold uppercase tracking-wider block">Remaining</span>
                  <span className={`text-base font-bold mt-1 block ${Number(budget.remainingBudget) < 0 ? 'text-red-600 font-black' : 'text-emerald-600'}`}>
                    {formatCurrency(budget.remainingBudget)}
                  </span>
                </div>
              </div>

              {/* Progress bar visualizer */}
              {Number(budget.monthlyLimit) > 0 && (
                <div className="space-y-2 pt-2">
                  <div className="flex justify-between text-xs font-semibold">
                    <span className="text-slate-500">Used Percentage</span>
                    <span className={budget.exceeded ? 'text-red-600 font-bold' : 'text-slate-700'}>
                      {budget.percentageUsed}%
                    </span>
                  </div>
                  <div className="w-full bg-slate-100 h-2.5 rounded-full overflow-hidden">
                    <div 
                      className={`h-full rounded-full transition-all duration-500 ${
                        budget.exceeded ? 'bg-red-500' : 'bg-indigo-600'
                      }`}
                      style={{ width: `${Math.min(budget.percentageUsed, 100)}%` }}
                    ></div>
                  </div>
                </div>
              )}
            </div>
          </div>

          <button
            onClick={handleOpenModal}
            className="mt-8 w-full bg-indigo-50 hover:bg-indigo-100 text-indigo-700 font-semibold py-2.5 px-4 rounded-lg text-sm transition-colors border border-indigo-100 flex items-center justify-center space-x-2"
          >
            <PenTool className="h-4 w-4" />
            <span>{Number(budget.monthlyLimit) > 0 ? 'Update Spending Limit' : 'Set Spending Limit'}</span>
          </button>
        </div>

      </div>

      {/* Set Monthly Limit Modal */}
      {isModalOpen && (
        <div className="fixed inset-0 bg-slate-900/50 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl max-w-md w-full border border-slate-200 shadow-2xl p-6 space-y-6">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-lg font-bold text-slate-900">Set Monthly Spending Limit</h3>
              <button 
                onClick={() => setIsModalOpen(false)}
                className="text-slate-400 hover:text-slate-600 p-1 hover:bg-slate-100 rounded-lg transition-colors"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {validationError && (
              <div className="bg-red-50 border border-red-200 text-red-700 p-3.5 rounded-lg flex items-start space-x-2 text-sm">
                <AlertCircle className="h-5 w-5 text-red-500 shrink-0 mt-0.5" />
                <span>{validationError}</span>
              </div>
            )}

            <form onSubmit={handleSaveBudget} className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-slate-700 mb-2">Monthly Budget Limit (₹) *</label>
                <input
                  type="number"
                  step="0.01"
                  value={inputLimit}
                  onChange={(e) => setInputLimit(e.target.value)}
                  placeholder="e.g. 10000"
                  className={`w-full px-4 py-2.5 border rounded-lg text-sm focus:outline-none focus:ring-2 transition-all ${
                    validationError 
                      ? 'border-red-300 focus:ring-red-500/20 focus:border-red-500' 
                      : 'border-slate-200 focus:ring-indigo-500/20 focus:border-indigo-500'
                  }`}
                  autoFocus
                />
              </div>

              <div className="flex items-center justify-end space-x-3 pt-4 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="bg-slate-100 hover:bg-slate-200 text-slate-700 py-2.5 px-4 rounded-lg text-sm font-medium transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="bg-indigo-600 hover:bg-indigo-700 text-white font-semibold py-2.5 px-4 rounded-lg text-sm transition-all shadow-md shadow-indigo-600/25 disabled:opacity-50"
                >
                  {saving ? 'Saving...' : 'Save Limit'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Expacker AI Assistant Drawer */}
      <AiAssistantDrawer isOpen={isAiOpen} onClose={() => setIsAiOpen(false)} />
    </div>
  );
}
