import React from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { LayoutDashboard, ReceiptText, PlusCircle, TrendingUp, LogOut, User as UserIcon } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="flex h-screen bg-slate-50 text-slate-800 font-sans">
      {/* Sidebar */}
      <aside className="w-64 bg-slate-900 text-slate-100 flex flex-col justify-between hidden md:flex border-r border-slate-800">
        <div>
          {/* Logo / Header */}
          <div className="p-6 border-b border-slate-800 flex items-center space-x-2">
            <TrendingUp className="h-8 w-8 text-indigo-400" />
            <span className="text-xl font-bold tracking-wider bg-gradient-to-r from-indigo-400 to-purple-400 bg-clip-text text-transparent font-mono">
              EXPACKER
            </span>
          </div>

          {/* Navigation Links */}
          <nav className="mt-6 px-4 space-y-1">
            <NavLink
              to="/"
              end
              className={({ isActive }) =>
                `flex items-center space-x-3 px-4 py-3 rounded-lg text-sm font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/30'
                    : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'
                }`
              }
            >
              <LayoutDashboard className="h-5 w-5" />
              <span>Dashboard</span>
            </NavLink>
            <NavLink
              to="/expenses"
              className={({ isActive }) =>
                `flex items-center space-x-3 px-4 py-3 rounded-lg text-sm font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/30'
                    : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'
                }`
              }
            >
              <ReceiptText className="h-5 w-5" />
              <span>Expenses</span>
            </NavLink>
            <NavLink
              to="/add"
              className={({ isActive }) =>
                `flex items-center space-x-3 px-4 py-3 rounded-lg text-sm font-medium transition-all ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/30'
                    : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'
                }`
              }
            >
              <PlusCircle className="h-5 w-5" />
              <span>Add Expense</span>
            </NavLink>
          </nav>
        </div>

        {/* User Info & Logout */}
        <div className="p-4 border-t border-slate-800 space-y-3">
          {user && (
            <div className="flex items-center space-x-3 px-2 py-1.5">
              <div className="h-9 w-9 rounded-full bg-indigo-600/30 border border-indigo-500/40 flex items-center justify-center text-indigo-300 font-bold shrink-0">
                {user.name ? user.name.charAt(0).toUpperCase() : <UserIcon className="h-4 w-4" />}
              </div>
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-slate-200 truncate">{user.name}</p>
                <p className="text-xs text-slate-400 truncate">{user.email}</p>
              </div>
            </div>
          )}

          <button
            onClick={handleLogout}
            className="w-full flex items-center justify-center space-x-2 px-3 py-2 text-xs font-semibold text-rose-400 hover:text-rose-300 hover:bg-rose-950/40 rounded-lg transition-colors border border-rose-900/30"
          >
            <LogOut className="h-4 w-4" />
            <span>Sign Out</span>
          </button>

          <div className="pt-2 text-center text-[10px] text-slate-500">
            <p className="font-semibold text-slate-400">Expacker v2.0 (JWT Secured)</p>
            <p className="font-mono text-[9px] mt-0.5">Spring Boot + React + MySQL</p>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col overflow-hidden">
        {/* Top Navbar */}
        <header className="h-16 bg-white border-b border-slate-200 flex items-center justify-between px-6">
          <div className="md:hidden flex items-center space-x-2">
            <TrendingUp className="h-6 w-6 text-indigo-600" />
            <span className="text-lg font-bold text-slate-900 tracking-wider">EXPACKER</span>
          </div>
          <div className="hidden md:block">
            <h1 className="text-sm font-medium text-slate-500">Expacker Expense Manager</h1>
          </div>

          {/* User profile & actions */}
          <div className="flex items-center space-x-4">
            {user && (
              <div className="hidden sm:flex items-center space-x-2 text-xs text-slate-600 bg-slate-100 py-1.5 px-3 rounded-full border border-slate-200">
                <span className="font-semibold text-slate-800">{user.name}</span>
                <span className="text-slate-400">({user.email})</span>
              </div>
            )}

            {/* Mobile Nav links */}
            <div className="flex md:hidden items-center space-x-3">
              <Link to="/" className="text-slate-600 hover:text-indigo-600 text-xs font-medium">Dashboard</Link>
              <Link to="/expenses" className="text-slate-600 hover:text-indigo-600 text-xs font-medium">Expenses</Link>
              <Link to="/add" className="text-slate-600 hover:text-indigo-600 text-xs font-medium">Add</Link>
              <button
                onClick={handleLogout}
                className="text-rose-600 hover:text-rose-700 text-xs font-semibold p-1"
                title="Sign Out"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          </div>
        </header>

        {/* View Content */}
        <main className="flex-1 overflow-x-hidden overflow-y-auto p-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
