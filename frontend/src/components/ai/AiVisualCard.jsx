import React from 'react';
import { TrendingUp, PiggyBank, Calendar, BarChart3, ShieldAlert } from 'lucide-react';

function formatINR(amount) {
  const num = Number(amount || 0);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(isNaN(num) ? 0 : num);
}

export default function AiVisualCard({ visualData }) {
  if (!visualData || typeof visualData !== 'object' || !visualData.type) {
    return null;
  }

  if (visualData.type === 'budget_plan') {
    const allocations = Array.isArray(visualData.allocations) ? visualData.allocations : [];
    return (
      <div className="mt-3 rounded-xl border border-violet-200 bg-violet-50/60 p-3.5 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center space-x-1.5 text-xs font-bold text-violet-800 uppercase tracking-wider">
            <PiggyBank className="h-4 w-4 text-violet-600" />
            <span>{visualData.days}-Day Budget Plan</span>
          </div>
          <span className="text-xs font-semibold text-violet-700 bg-white px-2 py-0.5 rounded-full border border-violet-200">
            {formatINR(visualData.dailySpendingLimit)}/day limit
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 text-center">
          <div className="bg-white rounded-lg p-2 border border-violet-100">
            <span className="block text-[10px] text-slate-400 uppercase font-semibold">Available</span>
            <span className="text-xs font-bold text-slate-800">{formatINR(visualData.availableAmount)}</span>
          </div>
          <div className="bg-white rounded-lg p-2 border border-violet-100">
            <span className="block text-[10px] text-slate-400 uppercase font-semibold">Spendable</span>
            <span className="text-xs font-bold text-violet-700">{formatINR(visualData.spendableBudget)}</span>
          </div>
          <div className="bg-white rounded-lg p-2 border border-emerald-100">
            <span className="block text-[10px] text-emerald-600 uppercase font-semibold">Savings Buffer</span>
            <span className="text-xs font-bold text-emerald-700">{formatINR(visualData.savingsBuffer)}</span>
          </div>
        </div>

        {allocations.length > 0 && (
          <div className="space-y-2 pt-1">
            {allocations.map((item) => (
              <div key={item.category} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-medium text-slate-700">{item.category}</span>
                  <span className="font-semibold text-slate-800">
                    {formatINR(item.allocatedAmount)} ({item.percentage}%)
                  </span>
                </div>
                <div className="w-full bg-violet-100 h-1.5 rounded-full overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-violet-600 to-purple-500 rounded-full"
                    style={{ width: `${Math.min(Number(item.percentage || 0), 100)}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    );
  }

  if (visualData.type === 'weekly_daily') {
    const days = Array.isArray(visualData.dailyComparison) ? visualData.dailyComparison : [];
    const maxAmt = Math.max(...days.map((d) => Number(d.amount || 0)), 1);

    return (
      <div className="mt-3 rounded-xl border border-violet-200 bg-violet-50/50 p-3.5 space-y-3">
        <div className="flex items-center justify-between text-xs">
          <div className="flex items-center space-x-1.5 font-bold text-violet-800 uppercase tracking-wider">
            <Calendar className="h-4 w-4 text-violet-600" />
            <span>Last 7 Days Trend</span>
          </div>
          <span className="font-bold text-slate-800">7d Total: {formatINR(visualData.last7DaysTotal)}</span>
        </div>

        {days.length > 0 && (
          <div className="grid grid-cols-7 gap-1.5 items-end h-24 pt-2">
            {days.map((d) => {
              const amt = Number(d.amount || 0);
              const heightPct = Math.max(Math.round((amt / maxAmt) * 100), amt > 0 ? 12 : 4);
              return (
                <div key={d.date} className="flex flex-col items-center justify-end h-full space-y-1" title={`${d.date}: ${formatINR(amt)}`}>
                  <div className="w-full flex-1 flex items-end justify-center">
                    <div
                      className={`w-full max-w-[24px] rounded-t-md transition-all ${
                        amt > 0 ? 'bg-gradient-to-t from-violet-600 to-purple-400' : 'bg-slate-200'
                      }`}
                      style={{ height: `${heightPct}%` }}
                    />
                  </div>
                  <span className="text-[10px] font-medium text-slate-500">{d.dayLabel}</span>
                </div>
              );
            })}
          </div>
        )}
      </div>
    );
  }

  if (visualData.type === 'monthly_comparison' && visualData.comparison) {
    const comp = visualData.comparison;
    const changes = Array.isArray(comp.biggestCategoryChanges) ? comp.biggestCategoryChanges : [];
    const pct = Number(comp.percentageChange || 0);
    const isUp = pct > 0;

    return (
      <div className="mt-3 rounded-xl border border-violet-200 bg-violet-50/50 p-3.5 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center space-x-1.5 text-xs font-bold text-violet-800 uppercase tracking-wider">
            <BarChart3 className="h-4 w-4 text-violet-600" />
            <span>Monthly Comparison</span>
          </div>
          <span className={`text-xs font-bold px-2 py-0.5 rounded-full ${isUp ? 'bg-rose-100 text-rose-700' : 'bg-emerald-100 text-emerald-700'}`}>
            {pct >= 0 ? `+${pct}%` : `${pct}%`}
          </span>
        </div>

        <div className="grid grid-cols-2 gap-2">
          <div className="bg-white rounded-lg p-2.5 border border-violet-100">
            <span className="block text-[10px] text-slate-400 font-semibold uppercase">{comp.previousMonthLabel}</span>
            <span className="text-sm font-bold text-slate-700">{formatINR(comp.previousMonthTotal)}</span>
          </div>
          <div className="bg-white rounded-lg p-2.5 border border-violet-200">
            <span className="block text-[10px] text-violet-600 font-semibold uppercase">{comp.currentMonthLabel}</span>
            <span className="text-sm font-bold text-violet-800">{formatINR(comp.currentMonthTotal)}</span>
          </div>
        </div>

        {changes.length > 0 && (
          <div className="space-y-1.5 pt-1">
            {changes.slice(0, 4).map((c) => (
              <div key={c.category} className="flex items-center justify-between text-xs bg-white/80 px-2.5 py-1.5 rounded-lg border border-slate-100">
                <span className="font-medium text-slate-700">{c.category}</span>
                <span className="text-slate-600">
                  {formatINR(c.currentAmount)} <span className="text-slate-400">vs {formatINR(c.previousAmount)}</span>
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    );
  }

  if (visualData.type === 'forecast' && visualData.forecast) {
    const f = visualData.forecast;
    const pctElapsed = f.daysInMonth > 0 ? Math.min(Math.round((f.daysElapsed / f.daysInMonth) * 100), 100) : 0;

    return (
      <div className="mt-3 rounded-xl border border-violet-200 bg-violet-50/50 p-3.5 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center space-x-1.5 text-xs font-bold text-violet-800 uppercase tracking-wider">
            <TrendingUp className="h-4 w-4 text-violet-600" />
            <span>Spending Forecast</span>
          </div>
          <span className="text-[10px] font-bold uppercase px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 border border-amber-200">
            Statistical Estimate
          </span>
        </div>

        {!f.sufficientData ? (
          <div className="flex items-start space-x-2 text-xs text-amber-800 bg-amber-50 p-2.5 rounded-lg border border-amber-200">
            <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
            <span>{f.explanation}</span>
          </div>
        ) : (
          <>
            <div className="grid grid-cols-2 gap-2">
              <div className="bg-white rounded-lg p-2.5 border border-violet-100">
                <span className="block text-[10px] text-slate-400 font-semibold uppercase">Spent ({f.daysElapsed}/{f.daysInMonth}d)</span>
                <span className="text-sm font-bold text-slate-800">{formatINR(f.spentSoFarThisMonth)}</span>
              </div>
              <div className="bg-white rounded-lg p-2.5 border border-violet-200">
                <span className="block text-[10px] text-violet-600 font-semibold uppercase">Est. Month-End</span>
                <span className="text-sm font-bold text-violet-700">{formatINR(f.expectedMonthlyExpenses)}</span>
              </div>
            </div>
            <div className="space-y-1">
              <div className="flex justify-between text-[11px] text-slate-500">
                <span>Month Progress</span>
                <span>{pctElapsed}% of days elapsed</span>
              </div>
              <div className="w-full bg-violet-100 h-1.5 rounded-full overflow-hidden">
                <div className="h-full bg-violet-600 rounded-full" style={{ width: `${pctElapsed}%` }} />
              </div>
            </div>
          </>
        )}
      </div>
    );
  }

  if (visualData.type === 'savings') {
    const recs = Array.isArray(visualData.recommendations) ? visualData.recommendations : [];
    return (
      <div className="mt-3 rounded-xl border border-emerald-200 bg-emerald-50/50 p-3.5 space-y-3">
        <div className="flex items-center space-x-1.5 text-xs font-bold text-emerald-800 uppercase tracking-wider">
          <PiggyBank className="h-4 w-4 text-emerald-600" />
          <span>Savings Potential (Estimate)</span>
        </div>
        <div className="grid grid-cols-2 gap-2">
          <div className="bg-white rounded-lg p-2.5 border border-emerald-100">
            <span className="block text-[10px] text-slate-400 font-semibold uppercase">Est. Monthly</span>
            <span className="text-sm font-bold text-emerald-700">{formatINR(visualData.estimatedMonthlySavingsPotential)}</span>
          </div>
          <div className="bg-white rounded-lg p-2.5 border border-emerald-100">
            <span className="block text-[10px] text-slate-400 font-semibold uppercase">Est. 6-Month</span>
            <span className="text-sm font-bold text-emerald-700">{formatINR(visualData.estimatedSixMonthSavingsPotential)}</span>
          </div>
        </div>
        {recs.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {recs.slice(0, 4).map((r) => (
              <span key={r.category} className="text-[11px] bg-white border border-emerald-200 text-emerald-800 px-2 py-0.5 rounded-full font-medium">
                {r.category}: {r.discretionary ? `~${formatINR(r.potentialMonthlySavings)}/mo` : 'Essential'}
              </span>
            ))}
          </div>
        )}
      </div>
    );
  }

  if (visualData.type === 'overview') {
    const cats = Array.isArray(visualData.categories) ? visualData.categories : [];
    const budgetLimit = Number(visualData.monthlyBudgetLimit || 0);
    const budgetPct = Number(visualData.budgetPercentageUsed || 0);

    return (
      <div className="mt-3 rounded-xl border border-violet-200 bg-violet-50/50 p-3.5 space-y-3">
        <div className="flex items-center justify-between text-xs">
          <span className="font-bold text-violet-800 uppercase tracking-wider">Category Breakdown</span>
          <span className="font-bold text-slate-800">This Month: {formatINR(visualData.currentMonthTotal)}</span>
        </div>

        {budgetLimit > 0 && (
          <div className="space-y-1 bg-white p-2.5 rounded-lg border border-violet-100">
            <div className="flex justify-between text-[11px] font-semibold">
              <span className="text-slate-600">Budget Usage ({formatINR(budgetLimit)})</span>
              <span className={budgetPct > 100 ? 'text-rose-600' : 'text-violet-700'}>{budgetPct}%</span>
            </div>
            <div className="w-full bg-slate-100 h-1.5 rounded-full overflow-hidden">
              <div
                className={`h-full rounded-full ${budgetPct > 100 ? 'bg-rose-500' : 'bg-violet-600'}`}
                style={{ width: `${Math.min(budgetPct, 100)}%` }}
              />
            </div>
          </div>
        )}

        {cats.length > 0 && (
          <div className="space-y-1.5">
            {cats.map((c) => {
              const displayAmount = Number(c.currentMonthAmount || 0) > 0 ? c.currentMonthAmount : c.totalAllTimeAmount;
              return (
                <div key={c.category} className="space-y-0.5">
                  <div className="flex justify-between text-xs">
                    <span className="font-medium text-slate-700">{c.category}</span>
                    <span className="font-semibold text-slate-800">
                      {formatINR(displayAmount)} ({c.sharePercentage}%)
                    </span>
                  </div>
                  <div className="w-full bg-violet-100 h-1.5 rounded-full overflow-hidden">
                    <div
                      className="h-full bg-gradient-to-r from-violet-600 to-purple-500 rounded-full"
                      style={{ width: `${Math.min(Number(c.sharePercentage || 0), 100)}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    );
  }

  return null;
}
