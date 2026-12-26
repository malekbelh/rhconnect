import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

type RequiredRole = 'CANDIDATE' | 'COMPANY' | 'ADMIN';

interface ProtectedRouteProps {
  children: React.ReactNode;
  requireRole?: RequiredRole;
}

/** Rôles acceptés par espace : les routes COMPANY acceptent aussi RECRUITER. */
const ACCEPTED_ROLES: Record<RequiredRole, string[]> = {
  CANDIDATE: ['CANDIDATE'],
  COMPANY: ['COMPANY', 'RECRUITER'],
  ADMIN: ['ADMIN'],
};

const hasRequiredRole = (required: RequiredRole, userRole: string | undefined, roles: unknown): boolean => {
  const owned: unknown[] = Array.isArray(roles) ? [userRole, ...roles] : [userRole];
  return ACCEPTED_ROLES[required].some((role) => owned.includes(role));
};

/** Page d'accueil de l'utilisateur quand l'espace demandé ne lui est pas ouvert. */
const homeFor = (userRole: string | undefined): string => {
  if (userRole === 'CANDIDATE') return '/candidate/dashboard';
  if (userRole === 'COMPANY' || userRole === 'RECRUITER') return '/company/dashboard';
  return '/';
};

const ProtectedRoute: React.FC<ProtectedRouteProps> = ({ children, requireRole }) => {
  const { accessToken, user, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-neutral-50">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-primary-500"></div>
      </div>
    );
  }

  if (!accessToken) {
    return <Navigate to="/auth/login" state={{ from: location }} replace />;
  }

  const userRole = user?.role || (user?.roles && user.roles[0]);

  if (requireRole && user && !hasRequiredRole(requireRole, userRole, user.roles)) {
    return <Navigate to={homeFor(userRole)} replace />;
  }

  return <>{children}</>;
};

export default ProtectedRoute;
