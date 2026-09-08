import React from 'react';
import { Link, NavLink, Outlet } from 'react-router-dom';
import { LayoutDashboard, ReceiptText, PlusCircle, TrendingUp } from 'lucide-react';

export default function Layout() {
  return (
    <div className="flex h-screen bg-slate-50 text-slate-800 font-sans">
      {/* Sidebar */}
      <aside className="w-64 bg-slate-900 text-slate-100 flex flex-col justify-between hidden md:flex border-r border-slate-800">
        <div>
          {/* Logo / Header */}
          <div className="p-6 border-b border-slate-800 flex items-center space-x-2">
            <TrendingUp className="h-8 w-8 text-indigo-400" />
            <span className="text-xl font-bold tracking-wider bg-gradient-to-r from-indigo-400 to-purple-400 bg-clip-text text-transparent font-mono">EXPACKER</span>
          </div>
          
          {/* Navigation Links */}
          <nav className="mt-6 px-4 space-y-1">
            <NavLink
              to="/"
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
        
        {/* Footer info (Interview Prep) */}
        <div className="p-4 border-t border-slate-800 text-xs text-slate-500 text-center">
          <p className="font-semibold">Expacker v1.0 (No Auth)</p>
          <p className="mt-1 font-mono text-[10px]">Spring Boot + React + MySQL</p>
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
          
          {/* Top Nav links for mobile */}
          <div className="flex md:hidden items-center space-x-4">
            <Link to="/" className="text-slate-600 hover:text-indigo-600 text-sm font-medium">Dashboard</Link>
            <Link to="/expenses" className="text-slate-600 hover:text-indigo-600 text-sm font-medium">Expenses</Link>
            <Link to="/add" className="text-slate-600 hover:text-indigo-600 text-sm font-medium">Add Expense</Link>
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
