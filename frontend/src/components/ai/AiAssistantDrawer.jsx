import React, { useState, useEffect, useRef, useCallback } from 'react';
import {
  Sparkles,
  X,
  Send,
  History,
  Trash2,
  Plus,
  AlertCircle,
  MessageSquare,
  Bot,
  User as UserIcon,
} from 'lucide-react';
import {
  sendAiChat,
  fetchAiConversations,
  fetchAiConversation,
  deleteAiConversation,
} from '../../api/aiClient';
import { getApiErrorMessage } from '../../api/client';
import AiVisualCard from './AiVisualCard';

const WELCOME_MESSAGE =
  "Hey! I'm Expacker AI. I can help you understand your expenses, manage your budget and save more money.";

const SUGGESTED_QUESTIONS = [
  'How can I manage my money?',
  'What is my highest expense?',
  'Show my daily expenses.',
  'How can I save more money?',
  'Compare this month with last month.',
  'Predict my monthly spending.',
];

function renderFormattedLine(line, idx) {
  // Simple safe inline bold rendering (**text**) without dangerouslySetInnerHTML
  const parts = line.split(/(\*\*[^*]+\*\*)/g);
  return (
    <p key={idx} className="leading-relaxed">
      {parts.map((part, i) => {
        if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
          return (
            <strong key={i} className="font-semibold text-slate-900">
              {part.slice(2, -2)}
            </strong>
          );
        }
        return <React.Fragment key={i}>{part}</React.Fragment>;
      })}
    </p>
  );
}

export default function AiAssistantDrawer({ isOpen, onClose }) {
  const [conversationId, setConversationId] = useState(null);
  const [messages, setMessages] = useState([]);
  const [conversations, setConversations] = useState([]);
  const [showHistory, setShowHistory] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [historyError, setHistoryError] = useState('');

  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');

  const messagesEndRef = useRef(null);
  const inputRef = useRef(null);
  const localMsgSeqRef = useRef(0);

  const loadConversations = useCallback(async () => {
    try {
      setLoadingHistory(true);
      setHistoryError('');
      const list = await fetchAiConversations();
      setConversations(list);
    } catch (err) {
      console.error('Failed to load AI conversations:', err);
      setHistoryError(getApiErrorMessage(err, 'Unable to load conversation history.'));
    } finally {
      setLoadingHistory(false);
    }
  }, []);

  useEffect(() => {
    if (isOpen) {
      loadConversations();
      setTimeout(() => inputRef.current?.focus(), 180);
    }
  }, [isOpen, loadConversations]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, sending]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  const handleNewConversation = () => {
    setConversationId(null);
    setMessages([]);
    setError('');
    setShowHistory(false);
    inputRef.current?.focus();
  };

  const handleOpenConversation = async (id) => {
    try {
      setError('');
      setLoadingHistory(true);
      const detail = await fetchAiConversation(id);
      setConversationId(detail.id);
      const mapped = (detail.messages || []).map((m) => ({
        id: m.id,
        role: m.role,
        message: m.message,
        insights: m.metadata?.insights || [],
        suggestions: m.metadata?.suggestions || [],
        visualData: m.metadata?.visualData || null,
        fallbackUsed: Boolean(m.metadata?.fallbackUsed),
      }));
      setMessages(mapped);
      setShowHistory(false);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to load conversation history.'));
    } finally {
      setLoadingHistory(false);
    }
  };

  const handleDeleteConversation = async (e, id) => {
    e.stopPropagation();
    try {
      await deleteAiConversation(id);
      setConversations((prev) => prev.filter((c) => c.id !== id));
      if (conversationId === id) {
        setConversationId(null);
        setMessages([]);
      }
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to delete conversation.'));
    }
  };

  const handleSend = async (overrideText = null) => {
    const text = (overrideText !== null ? overrideText : input).trim();
    if (!text || sending) return;

    setError('');
    if (overrideText === null) {
      setInput('');
    }

    localMsgSeqRef.current += 1;
    const tempUserMsg = {
      id: `local-user-${localMsgSeqRef.current}`,
      role: 'USER',
      message: text,
    };
    setMessages((prev) => [...prev, tempUserMsg]);

    try {
      setSending(true);
      const res = await sendAiChat(text, conversationId);
      setConversationId(res.conversationId);

      localMsgSeqRef.current += 1;
      const assistantMsg = {
        id: `local-ai-${localMsgSeqRef.current}`,
        role: 'ASSISTANT',
        message: res.reply,
        insights: res.insights || [],
        suggestions: res.suggestions || [],
        visualData: res.visualData || null,
        fallbackUsed: Boolean(res.fallbackUsed),
      };

      setMessages((prev) => [...prev, assistantMsg]);
      loadConversations();
    } catch (err) {
      setMessages((prev) => prev.filter((m) => m.id !== tempUserMsg.id));
      if (overrideText === null) {
        setInput(text);
      }
      setError(getApiErrorMessage(err, 'Expacker AI could not respond right now. Please try again.'));
    } finally {
      setSending(false);
    }
  };

  const handleInputKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSend();
    }
  };

  return (
    <div
      className={`fixed inset-0 z-50 transition-opacity duration-300 ${
        isOpen ? 'opacity-100 pointer-events-auto' : 'opacity-0 pointer-events-none'
      }`}
      aria-hidden={!isOpen}
    >
      {/* Backdrop */}
      <div
        onClick={onClose}
        className="absolute inset-0 bg-slate-900/45 backdrop-blur-xs transition-opacity"
      />

      {/* Slide-over Drawer */}
      <aside
        className={`absolute top-0 right-0 h-dvh sm:h-full w-full sm:max-w-lg md:max-w-xl bg-white shadow-2xl border-l border-slate-200 flex flex-col transform transition-transform duration-300 ease-out ${
          isOpen ? 'translate-x-0' : 'translate-x-full'
        }`}
      >
        {/* Header */}
        <div className="px-4 sm:px-5 py-4 bg-gradient-to-r from-violet-700 via-purple-700 to-indigo-700 text-white flex items-center justify-between shrink-0">
          <div className="flex items-center space-x-3 min-w-0">
            <div className="h-10 w-10 rounded-xl bg-white/15 backdrop-blur-sm border border-white/20 flex items-center justify-center shadow-inner shrink-0">
              <Sparkles className="h-5 w-5 text-violet-100" />
            </div>
            <div>
              <div className="flex items-center space-x-2">
                <h3 className="font-bold text-base tracking-tight">Expacker AI</h3>
                <span className="inline-flex items-center space-x-1 text-[10px] font-semibold bg-emerald-400/20 text-emerald-100 border border-emerald-300/30 px-2 py-0.5 rounded-full">
                  <span className="h-1.5 w-1.5 rounded-full bg-emerald-300 animate-pulse" />
                  <span>Ready</span>
                </span>
              </div>
              <p className="text-xs text-violet-100/90">Your Personal Finance Assistant</p>
            </div>
          </div>

          <div className="flex items-center space-x-1.5">
            <button
              type="button"
              onClick={() => setShowHistory((prev) => !prev)}
              className={`p-2 rounded-lg text-xs font-medium transition-colors flex items-center space-x-1 ${
                showHistory ? 'bg-white/25 text-white' : 'hover:bg-white/15 text-violet-100'
              }`}
              title="Conversation History"
            >
              <History className="h-4 w-4" />
              <span className="hidden sm:inline">History</span>
            </button>

            <button
              type="button"
              onClick={handleNewConversation}
              className="p-2 rounded-lg hover:bg-white/15 text-violet-100 transition-colors flex items-center space-x-1 text-xs font-medium"
              title="New / Clear Conversation"
            >
              <Plus className="h-4 w-4" />
              <span className="hidden sm:inline">New</span>
            </button>

            <button
              type="button"
              onClick={onClose}
              className="p-2 rounded-lg hover:bg-white/15 text-violet-100 transition-colors"
              aria-label="Close AI Assistant"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        {/* History Overlay Panel */}
        {showHistory ? (
          <div className="flex-1 overflow-y-auto p-5 bg-slate-50 space-y-4">
            <div className="flex items-center justify-between">
              <h4 className="text-sm font-bold text-slate-800">Saved Conversations</h4>
              <button
                type="button"
                onClick={handleNewConversation}
                className="text-xs font-semibold text-violet-600 hover:text-violet-800 flex items-center space-x-1"
              >
                <Plus className="h-3.5 w-3.5" />
                <span>Start New Chat</span>
              </button>
            </div>

            {loadingHistory ? (
              <div className="py-12 text-center text-slate-400 text-sm">Loading history...</div>
            ) : historyError ? (
              <div className="p-4 rounded-xl border border-rose-200 bg-rose-50 text-rose-700 text-xs flex items-center justify-between">
                <span>{historyError}</span>
                <button
                  type="button"
                  onClick={loadConversations}
                  className="font-semibold underline ml-2 shrink-0"
                >
                  Retry
                </button>
              </div>
            ) : conversations.length === 0 ? (
              <div className="py-14 text-center text-slate-400 space-y-2 bg-white rounded-xl border border-slate-200">
                <MessageSquare className="h-8 w-8 mx-auto text-slate-300" />
                <p className="text-sm font-medium text-slate-600">No saved conversations yet</p>
                <p className="text-xs">Ask Expacker AI a question to start your first session.</p>
              </div>
            ) : (
              <div className="space-y-2">
                {conversations.map((conv) => (
                  <div
                    key={conv.id}
                    onClick={() => handleOpenConversation(conv.id)}
                    className={`group p-3.5 rounded-xl border cursor-pointer transition-all flex items-center justify-between ${
                      conv.id === conversationId
                        ? 'bg-violet-50 border-violet-300 shadow-xs'
                        : 'bg-white border-slate-200 hover:border-violet-200 hover:bg-violet-50/30'
                    }`}
                  >
                    <div className="min-w-0 pr-3">
                      <p className="text-sm font-semibold text-slate-800 truncate">{conv.title}</p>
                      <p className="text-[11px] text-slate-400 mt-0.5">
                        {conv.messageCount} messages •{' '}
                        {new Date(conv.updatedAt || conv.createdAt).toLocaleDateString('en-IN', {
                          day: 'numeric',
                          month: 'short',
                        })}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={(e) => handleDeleteConversation(e, conv.id)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 transition-colors shrink-0"
                      title="Delete Conversation"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : (
          /* Chat Body */
          <div className="flex-1 overflow-y-auto p-4 sm:p-5 bg-slate-50 space-y-4">
            {/* Welcome Card */}
            <div className="flex items-start space-x-2.5">
              <div className="h-8 w-8 rounded-lg bg-violet-100 text-violet-700 flex items-center justify-center shrink-0 mt-0.5">
                <Bot className="h-4.5 w-4.5" />
              </div>
              <div className="bg-white border border-slate-200 rounded-2xl rounded-tl-sm p-3.5 shadow-xs text-sm text-slate-700 max-w-[90%]">
                <p className="leading-relaxed">{WELCOME_MESSAGE}</p>
              </div>
            </div>

            {/* Suggested Question Cards (shown when conversation is fresh) */}
            {messages.length === 0 && (
              <div className="space-y-2.5 pl-10">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                  Suggested Questions
                </p>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                  {SUGGESTED_QUESTIONS.map((q) => (
                    <button
                      key={q}
                      type="button"
                      onClick={() => handleSend(q)}
                      disabled={sending}
                      className="text-left text-xs font-medium text-slate-700 bg-white hover:bg-violet-50 hover:text-violet-800 border border-slate-200 hover:border-violet-300 rounded-xl px-3.5 py-2.5 transition-all shadow-2xs disabled:opacity-50"
                    >
                      {q}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {/* Message Thread */}
            {messages.map((msg) => {
              const isUser = msg.role === 'USER';
              if (isUser) {
                return (
                  <div key={msg.id} className="flex items-start justify-end space-x-2.5">
                    <div className="bg-gradient-to-r from-violet-600 to-purple-600 text-white rounded-2xl rounded-tr-sm px-4 py-2.5 shadow-sm text-sm max-w-[82%] whitespace-pre-wrap">
                      {msg.message}
                    </div>
                    <div className="h-8 w-8 rounded-lg bg-violet-600 text-white flex items-center justify-center shrink-0 mt-0.5">
                      <UserIcon className="h-4 w-4" />
                    </div>
                  </div>
                );
              }

              const lines = (msg.message || '').split('\n').filter((l, idx, arr) => l.trim() !== '' || (idx > 0 && arr[idx - 1].trim() !== ''));

              return (
                <div key={msg.id} className="flex items-start space-x-2.5">
                  <div className="h-8 w-8 rounded-lg bg-violet-100 text-violet-700 flex items-center justify-center shrink-0 mt-0.5">
                    <Bot className="h-4.5 w-4.5" />
                  </div>
                  <div className="bg-white border border-slate-200 rounded-2xl rounded-tl-sm p-3.5 shadow-xs text-sm text-slate-700 max-w-[90%] space-y-2">
                    <div className="space-y-1.5">
                      {lines.map((line, i) => renderFormattedLine(line, i))}
                    </div>

                    {Array.isArray(msg.insights) && msg.insights.length > 0 && (
                      <div className="flex flex-wrap gap-1.5 pt-1">
                        {msg.insights.map((ins, i) => (
                          <span
                            key={i}
                            className="text-[11px] font-medium bg-violet-50 text-violet-700 border border-violet-200 px-2 py-0.5 rounded-full"
                          >
                            {ins}
                          </span>
                        ))}
                      </div>
                    )}

                    <AiVisualCard visualData={msg.visualData} />

                    {Array.isArray(msg.suggestions) && msg.suggestions.length > 0 && (
                      <div className="pt-2 border-t border-slate-100 flex flex-wrap gap-1.5">
                        {msg.suggestions.map((sug, i) => (
                          <button
                            key={i}
                            type="button"
                            onClick={() => handleSend(sug)}
                            disabled={sending}
                            className="text-[11px] font-medium text-violet-700 bg-violet-50/70 hover:bg-violet-100 border border-violet-200 rounded-lg px-2.5 py-1 transition-colors disabled:opacity-50"
                          >
                            {sug}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              );
            })}

            {/* Typing Indicator */}
            {sending && (
              <div className="flex items-start space-x-2.5">
                <div className="h-8 w-8 rounded-lg bg-violet-100 text-violet-700 flex items-center justify-center shrink-0">
                  <Bot className="h-4.5 w-4.5" />
                </div>
                <div className="bg-white border border-slate-200 rounded-2xl rounded-tl-sm px-4 py-3 shadow-xs flex items-center space-x-1.5">
                  <span className="h-2 w-2 rounded-full bg-violet-500 animate-bounce" style={{ animationDelay: '0ms' }} />
                  <span className="h-2 w-2 rounded-full bg-violet-500 animate-bounce" style={{ animationDelay: '150ms' }} />
                  <span className="h-2 w-2 rounded-full bg-violet-500 animate-bounce" style={{ animationDelay: '300ms' }} />
                </div>
              </div>
            )}

            {/* Error Notice */}
            {error && (
              <div className="bg-rose-50 border border-rose-200 text-rose-700 p-3 rounded-xl flex items-start space-x-2 text-xs">
                <AlertCircle className="h-4 w-4 text-rose-500 shrink-0 mt-0.5" />
                <span>{error}</span>
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>
        )}

        {/* Input Section */}
        <div className="p-4 bg-white border-t border-slate-200 space-y-2 shrink-0">
          <div className="flex items-end space-x-2">
            <textarea
              ref={inputRef}
              rows={2}
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleInputKeyDown}
              placeholder="Ask Expacker AI (e.g. I have ₹10000 for 30 days)..."
              disabled={sending}
              className="flex-1 resize-none px-3.5 py-2.5 border border-slate-200 rounded-xl text-sm focus:outline-none focus:ring-2 focus:ring-violet-500/25 focus:border-violet-500 transition-all disabled:bg-slate-50"
            />
            <button
              type="button"
              onClick={() => handleSend()}
              disabled={sending || !input.trim()}
              className="h-11 px-4 rounded-xl bg-gradient-to-r from-violet-600 to-purple-600 hover:from-violet-700 hover:to-purple-700 text-white font-semibold text-sm shadow-md shadow-violet-600/20 flex items-center justify-center transition-all disabled:opacity-45 shrink-0"
              aria-label="Send message"
            >
              <Send className="h-4 w-4" />
            </button>
          </div>
          <div className="flex items-center justify-between text-[11px] text-slate-400">
            <span>Enter to send • Shift + Enter for new line</span>
            {messages.length > 0 && (
              <button
                type="button"
                onClick={handleNewConversation}
                className="text-violet-600 hover:text-violet-800 font-medium"
              >
                Clear conversation
              </button>
            )}
          </div>
        </div>
      </aside>
    </div>
  );
}
