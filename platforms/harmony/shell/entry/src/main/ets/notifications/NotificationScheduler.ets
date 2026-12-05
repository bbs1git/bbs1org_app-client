import { common } from '@kit.AbilityKit';
import { workScheduler } from '@kit.BackgroundTasksKit';
import { NotificationPrefs } from './NotificationPrefs';

export class NotificationScheduler {
  private static readonly WORK_ID: number = 4201;

  static async schedule(context: common.Context): Promise<boolean> {
    let minutes = await NotificationPrefs.getInterval(context);
    let workInfo: workScheduler.WorkInfo = {
      workId: NotificationScheduler.WORK_ID,
      bundleName: 'org.bbs1.app',
      abilityName: 'NotificationWorkAbility',
      networkType: workScheduler.NetworkType.NETWORK_TYPE_ANY,
      isRepeat: true,
      repeatInterval: minutes * 60 * 1000,
      isPersisted: true,
      isAdaptiveInterval: false
    };
    try {
      let accepted = await workScheduler.startWork(workInfo);
      return accepted;
    } catch (error) {
      console.error(`bbs1 work schedule failed: ${JSON.stringify(error)}`);
      return false;
    }
  }
}
