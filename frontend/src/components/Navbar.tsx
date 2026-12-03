import { NavLink, useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { useCurrentUser, useLogout } from '@/shared/api/queries';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';

export default function Navbar() {
  const navigate = useNavigate();
  const token = useAuthStore((s) => s.token);
  const { data: user, isPending } = useCurrentUser();
  const logout = useLogout();

  const handleLogout = () => {
    logout();
    navigate('/');
  };

  return (
    <header className="sticky top-0 z-50 bg-background-50 min-h-full border-b-1 border-black">
      <div className="w-full flex items-center justify-between py-4 px-20">
        <NavLink to="/" className="flex items-center gap-2">
          <div className="text-xl font-extrabold text-primary-700">SaLoB</div>
        </NavLink>
        <div>
          {user ? (
            <div className="flex items-center gap-3">
              <Avatar className="h-8 w-8">
                <AvatarImage src={user.avatarUrl ?? undefined} alt={user.username} />
                <AvatarFallback>{user.username[0].toUpperCase()}</AvatarFallback>
              </Avatar>
              <span className="text-sm font-medium text-gray-700">{user.username}</span>
              <button
                type="button"
                onClick={handleLogout}
                className="rounded-full border border-gray-300 px-4 py-2 text-sm font-medium text-gray-600 transition-colors duration-250 hover:bg-gray-100"
              >
                Logout
              </button>
            </div>
          ) : token && isPending ? (
            <div className="h-8 w-8 animate-pulse rounded-full bg-gray-200" aria-label="Loading account" />
          ) : (
            <button
              type="button"
              onClick={() => navigate('/login')}
              className="rounded-full bg-primary-700 px-4 py-2 text-sm font-medium text-primary-50 transition-colors duration-250 hover:bg-primary-100 hover:text-primary-700 hover:font-weight-bold"
            >
              Login
            </button>
          )}
        </div>
      </div>
    </header>
  );
}
