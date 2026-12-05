export class NotificationNavigation {
  private static pendingUrl: string = '';

  static set(url: string): void {
    NotificationNavigation.pendingUrl = url;
  }

  static take(): string {
    let value = NotificationNavigation.pendingUrl;
    NotificationNavigation.pendingUrl = '';
    return value;
  }
}
