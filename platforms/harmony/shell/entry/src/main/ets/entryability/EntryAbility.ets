import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { NotificationApi } from '../notifications/NotificationApi';
import { NotificationNavigation } from '../notifications/NotificationNavigation';
import { NotificationScheduler } from '../notifications/NotificationScheduler';

export default class EntryAbility extends UIAbility {
  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    this.applyNotificationWant(want);
    NotificationScheduler.schedule(this.context).catch((error: Object) => {
      console.warn(`bbs1 schedule on create: ${JSON.stringify(error)}`);
    });
  }

  onNewWant(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    this.applyNotificationWant(want);
  }

  onForeground(): void {
    NotificationScheduler.schedule(this.context).catch((error: Object) => {
      console.warn(`bbs1 schedule on foreground: ${JSON.stringify(error)}`);
    });
    NotificationApi.check(this.context, true).catch((error: Object) => {
      console.warn(`bbs1 check on foreground: ${JSON.stringify(error)}`);
    });
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.loadContent('pages/Index');
  }

  private applyNotificationWant(want: Want): void {
    let parameters = want.parameters;
    if (parameters === undefined) {
      return;
    }
    let value = parameters['notification_url'];
    if (typeof value === 'string' && value.startsWith('https://bbs1.org/')) {
      NotificationNavigation.set(value);
      this.context.eventHub.emit('bbs1NotificationUrl', value);
    }
  }
}
