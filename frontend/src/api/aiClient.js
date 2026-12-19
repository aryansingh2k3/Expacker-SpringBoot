import client from './client';

export async function sendAiChat(message, conversationId = null) {
  const response = await client.post('/ai/chat', {
    message,
    conversationId,
  });
  return response.data;
}

export async function fetchAiConversations() {
  const response = await client.get('/ai/conversations');
  return Array.isArray(response.data) ? response.data : [];
}

export async function fetchAiConversation(conversationId) {
  const response = await client.get(`/ai/conversations/${encodeURIComponent(conversationId)}`);
  return response.data;
}

export async function deleteAiConversation(conversationId) {
  await client.delete(`/ai/conversations/${encodeURIComponent(conversationId)}`);
}

export async function fetchAiInsights() {
  const response = await client.get('/ai/insights');
  return response.data;
}

export async function fetchSpendingSummary() {
  const response = await client.get('/ai/spending-summary');
  return response.data;
}

export async function createAiBudgetPlan(payload) {
  const response = await client.post('/ai/budget-plan', payload);
  return response.data;
}

export async function fetchSavingsAnalysis() {
  const response = await client.get('/ai/savings-analysis');
  return response.data;
}

export async function fetchSpendingForecast() {
  const response = await client.get('/ai/spending-forecast');
  return response.data;
}
