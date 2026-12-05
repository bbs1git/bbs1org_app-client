import { common } from '@kit.AbilityKit';
import { NotificationApi } from '../notifications/NotificationApi';
import { NotificationPrefs } from '../notifications/NotificationPrefs';
import { NotificationPublisher } from '../notifications/NotificationPublisher';
import { NotificationScheduler } from '../notifications/NotificationScheduler';

@Component
export struct NotificationSettingsPage {
  @State intervalMinutes: number = NotificationPrefs.DEFAULT_MINUTES;
  @State enabled: boolean = false;
  @State feedback: string = '';

  aboutToAppear(): void {
    let context = getContext(this) as common.UIAbilityContext;
    NotificationPrefs.getInterval(context).then((minutes: number) => {
      this.intervalMinutes = minutes;
    });
    NotificationPublisher.isEnabled().then((enabled: boolean) => {
      this.enabled = enabled;
    });
  }

  private saveInterval(minutes: number): void {
    let context = getContext(this) as common.UIAbilityContext;
    NotificationPrefs.setInterval(context, minutes).then(() => {
      this.intervalMinutes = minutes;
      return NotificationScheduler.schedule(context);
    }).then((accepted: boolean) => {
      this.feedback = accepted
        ? `已改为${NotificationPrefs.label(minutes)}`
        : '系统未接受后台任务，请检查省电设置';
      NotificationApi.check(context, true).catch(() => {
      });
    }).catch((error: Object) => {
      this.feedback = `保存失败：${JSON.stringify(error)}`;
    });
  }

  private requestPermission(): void {
    let context = getContext(this) as common.UIAbilityContext;
    NotificationPublisher.requestPermission(context).then((enabled: boolean) => {
      this.enabled = enabled;
      this.feedback = enabled ? '通知权限已开启' : '尚未允许通知';
    });
  }

  private async sendTest(): Promise<void> {
    let context = getContext(this) as common.UIAbilityContext;
    if (!this.enabled) {
      this.enabled = await NotificationPublisher.requestPermission(context);
    }
    if (!this.enabled) {
      this.feedback = '请先允许通知权限';
      return;
    }
    try {
      await NotificationPublisher.publishTest();
      this.feedback = '测试通知已发送';
    } catch (error) {
      this.feedback = `发送失败：${JSON.stringify(error)}`;
    }
  }

  @Builder
  intervalRow(minutes: number) {
    Row() {
      Text(NotificationPrefs.label(minutes))
        .fontSize(16)
        .fontColor('#1E2622')
        .layoutWeight(1)
      if (this.intervalMinutes === minutes) {
        Text('✓')
          .fontSize(20)
          .fontWeight(FontWeight.Bold)
          .fontColor('#1F883D')
      }
    }
    .width('100%')
    .height(48)
    .padding({ left: 14, right: 14 })
    .backgroundColor(this.intervalMinutes === minutes ? '#EEFAF3' : Color.White)
    .borderRadius(8)
    .onClick(() => {
      this.saveInterval(minutes);
    })
  }

  build() {
    Scroll() {
      Column({ space: 12 }) {
        Text('通知设置')
          .fontSize(26)
          .fontWeight(FontWeight.Bold)
          .fontColor('#19201C')
          .width('100%')
          .margin({ top: 20 })

        Text('后台检查间隔')
          .fontSize(18)
          .fontWeight(FontWeight.Medium)
          .width('100%')
          .margin({ top: 12 })

        Text('最短 15 分钟。系统会根据电量、网络和使用习惯统一调度，实际时间可能晚于设定值；打开应用或加载页面时会立即检查。')
          .fontSize(13)
          .fontColor('#5F6964')
          .lineHeight(20)
          .width('100%')

        Column({ space: 6 }) {
          ForEach(NotificationPrefs.OPTIONS, (minutes: number) => {
            this.intervalRow(minutes)
          }, (minutes: number) => minutes.toString())
        }
        .width('100%')
        .padding(8)
        .backgroundColor('#F1F3F2')
        .borderRadius(12)

        Text('通知权限')
          .fontSize(18)
          .fontWeight(FontWeight.Medium)
          .width('100%')
          .margin({ top: 20 })

        Text(this.enabled ? '通知权限已开启，有新回复、提及或私信时会发系统通知。' : '通知权限未开启，客户端无法弹出提醒。')
          .fontSize(14)
          .fontColor('#5F6964')
          .lineHeight(21)
          .width('100%')

        Button(this.enabled ? '重新检查通知权限' : '允许通知')
          .width('100%')
          .height(46)
          .fontSize(16)
          .backgroundColor('#1F883D')
          .onClick(() => {
            this.requestPermission();
          })

        Button('发送测试通知')
          .width('100%')
          .height(46)
          .fontSize(16)
          .backgroundColor('#E7F3EA')
          .fontColor('#1F883D')
          .onClick(() => {
            this.sendTest();
          })

        Text('使用说明')
          .fontSize(18)
          .fontWeight(FontWeight.Medium)
          .width('100%')
          .margin({ top: 20 })

        Text('先在“论坛”页登录 bbs1.org。客户端复用 WebView 登录状态，不会再次要求账号密码。后台检查不是即时推送，HarmonyOS 可能根据省电策略延后执行。')
          .fontSize(14)
          .fontColor('#5F6964')
          .lineHeight(22)
          .width('100%')
          .margin({ bottom: 28 })

        if (this.feedback.length > 0) {
          Text(this.feedback)
            .fontSize(13)
            .fontColor('#1F883D')
            .width('100%')
            .padding(10)
            .backgroundColor('#EEFAF3')
            .borderRadius(8)
            .margin({ bottom: 24 })
        }
      }
      .width('100%')
      .padding({ left: 20, right: 20 })
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#F6F7F7')
  }
}
