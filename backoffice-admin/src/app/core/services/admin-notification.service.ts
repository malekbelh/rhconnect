import { API_BASE } from '../api-base';
import { AuthService } from '../auth.service';
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, interval } from 'rxjs';
import { filter, map, switchMap, catchError, tap } from 'rxjs/operators';
import { of } from 'rxjs';

export interface AdminNotification {
  id: string;
  type: string;
  title: string;
  message: string;
  link?: string;
  createdAt: string;
  read: boolean;
}

function toBackofficeRoute(link?: string): string | undefined {
  if (!link) return undefined;
  const section = link.replace(/^\/admin(?=\/|$)/, '').split('/')[1] ?? '';
  return '/' + (section === 'candidates' ? 'users' : section || 'dashboard');
}

export interface UnreadCountResponse {
  unreadCount: number;
}

@Injectable({
  providedIn: 'root'
})
export class AdminNotificationService {

  private notificationsSubject = new BehaviorSubject<AdminNotification[]>([]);
  private unreadCountSubject = new BehaviorSubject<number>(0);

  public notifications$ = this.notificationsSubject.asObservable();
  public unreadCount$ = this.unreadCountSubject.asObservable();

  constructor(
    private http: HttpClient,
    private auth: AuthService
  ) {
    this.startPolling();
  }

  /**
   * Récupère les notifications non lues pour l'admin
   */
  getAdminNotifications(): Observable<AdminNotification[]> {
    // Évite un appel 401 inutile (et une erreur console) si aucune session valide n'est active.
    if (!this.auth.isAuthenticated()) {
      return of([]);
    }
    return this.http.get<AdminNotification[]>(`${API_BASE}/admin/notifications`)
      .pipe(
        // Garde défensive : si la réponse n'est pas un tableau JSON valide, évite un TypeError sur .map().
        map(notifications => Array.isArray(notifications) ? notifications : []),
        // Le backend préfixe ses liens par /admin et peut viser un détail (/admin/applications/{id}) ;
        // le back-office n'a qu'une page par section.
        map(notifications => notifications.map(n => ({ ...n, link: toBackofficeRoute(n.link) }))),
        tap(notifications => this.notificationsSubject.next(notifications)),
        catchError(error => {
          console.error('Erreur lors de la récupération des notifications:', error);
          return of([]);
        })
      );
  }

  /**
   * Récupère le nombre de notifications non lues
   */
  getUnreadCount(): Observable<number> {
    if (!this.auth.isAuthenticated()) {
      return of(0);
    }
    return this.http.get<UnreadCountResponse>(`${API_BASE}/admin/notifications/count`)
      .pipe(
        // Garde défensive : évite une erreur runtime si la réponse JSON ne contient pas unreadCount.
        map(response => (typeof response?.unreadCount === 'number' ? response.unreadCount : 0)),
        tap(count => this.unreadCountSubject.next(count)),
        catchError(error => {
          console.error('Erreur lors de la récupération du nombre de notifications:', error);
          return of(0);
        })
      );
  }

  /**
   * Marque une notification comme lue
   */
  markAsRead(notificationId: string): Observable<void> {
    return this.http.patch<void>(`${API_BASE}/admin/notifications/${notificationId}/read`, {})
      .pipe(
        tap(() => {
          const notifications = this.notificationsSubject.value;
          const updated = notifications.map(n => 
            n.id === notificationId ? { ...n, read: true } : n
          );
          this.notificationsSubject.next(updated);
          // Mettre à jour le nombre de notifications non lues
          const unreadCount = this.unreadCountSubject.value - 1;
          this.unreadCountSubject.next(Math.max(0, unreadCount));
        }),
        catchError(error => {
          console.error('Erreur lors du marquage comme lu:', error);
          return of(undefined);
        })
      );
  }

  /**
   * Supprime une notification
   */
  deleteNotification(notificationId: string): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/admin/notifications/${notificationId}`)
      .pipe(
        tap(() => {
          const notifications = this.notificationsSubject.value
            .filter(n => n.id !== notificationId);
          this.notificationsSubject.next(notifications);
          // Mettre à jour le nombre de notifications non lues
          const unreadCount = this.unreadCountSubject.value - 1;
          this.unreadCountSubject.next(Math.max(0, unreadCount));
        }),
        catchError(error => {
          console.error('Erreur lors de la suppression:', error);
          return of(undefined);
        })
      );
  }

  /**
   * Lance le polling des notifications toutes les 30 secondes
   */
  private startPolling(): void {
    // Charge les notifications au démarrage
    this.loadNotifications();

    // Puis poll toutes les 30 secondes uniquement si l'admin est authentifié
    interval(30000)
      .pipe(
        filter(() => this.auth.isAuthenticated()),
        switchMap(() => {
          const previous = this.unreadCountSubject.value;
          return this.getUnreadCount().pipe(map(count => ({ count, previous })));
        })
      )
      .subscribe({
        next: ({ count, previous }) => {
          // getUnreadCount() met déjà le compteur à jour : comparer avec la valeur précédente
          if (count > previous) {
            this.loadNotifications();
          }
        },
        error: (error) => console.error('Erreur dans le polling:', error)
      });
  }

  /**
   * Charge les notifications et met à jour les observables
   */
  private loadNotifications(): void {
    this.getAdminNotifications().subscribe();
    this.getUnreadCount().subscribe();
  }

  /**
   * Retourne les notifications actuelles
   */
  getCurrentNotifications(): AdminNotification[] {
    return this.notificationsSubject.value;
  }

  /**
   * Retourne le nombre actuel de notifications non lues
   */
  getCurrentUnreadCount(): number {
    return this.unreadCountSubject.value;
  }
}
