import { createBrowserRouter, RouterProvider } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { useEffect } from 'react';
import { useAuthStore } from '@/stores/authStore';
import { api } from '@/shared/api/endpoints';
import { queryClient } from '@/shared/api/queryClient';
import LeLayout from './components/layout';
import HomePage from './pages/HomePage';
import Dashboard from './pages/Dashboard';
import Analytics from './pages/Analytics';
import Reports from './pages/Reports';
import Login from './pages/Login';
import FoodEntryDetailPage from './pages/FoodEntryDetailPage';

function AuthInitializer({ children }: { children: React.ReactNode }) {
  const { token, user, setUser } = useAuthStore();

  useEffect(() => {
    if (token && !user) {
      api.users
        .me()
        .then((data) => setUser(data))
        .catch(() => {
          // token expired or invalid
        });
    }
  }, [token, user]); // eslint-disable-line react-hooks/exhaustive-deps

  return <>{children}</>;
}

const router = createBrowserRouter([
  {
    path: '/',
    element: <LeLayout />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'dashboard', element: <Dashboard /> },
      { path: 'analytics', element: <Analytics /> },
      { path: 'reports', element: <Reports /> },
      { path: 'food-entry/:foodEntryId', element: <FoodEntryDetailPage /> },
    ],
  },
  {
    path: '/login',
    element: <Login />,
  },
]);

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthInitializer>
        <RouterProvider router={router} />
      </AuthInitializer>
    </QueryClientProvider>
  );
}

export default App;
