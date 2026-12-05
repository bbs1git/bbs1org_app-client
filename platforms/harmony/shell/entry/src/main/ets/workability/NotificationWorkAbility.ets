import { WorkSchedulerExtensionAbility, workScheduler } from '@kit.BackgroundTasksKit';
import { NotificationApi } from '../notifications/NotificationApi';

export default class NotificationWorkAbility extends WorkSchedulerExtensionAbility {
  onWorkStart(workInfo: workScheduler.WorkInfo): void {
    NotificationApi.check(this.context, true)
      .then(() => {
        console.info(`bbs1 notification work finished: ${workInfo.workId}`);
      })
      .catch((error: Object) => {
        console.warn(`bbs1 notification work failed: ${JSON.stringify(error)}`);
      });
  }

  onWorkStop(workInfo: workScheduler.WorkInfo): void {
    console.info(`bbs1 notification work stopped: ${workInfo.workId}`);
  }
}
