import { common, wantAgent } from '@kit.AbilityKit';
import { notificationManager } from '@kit.NotificationKit';
import { LatestNotification, BASE_URL } from './NotificationTypes';

export class NotificationPublisher {
  static async isEnabled(): Promise<boolean> {
    try {
      return await notificationManager.isNotificationEnabled();
    } catch (error) {
      console.warn(`bbs1 notification state: ${JSON.stringify(error)}`);
      return false;
    }
  }

  static async requestPermission(context: common.UIAbilityContext): Promise<boolean> {
    try {
      await notificationManager.requestEnableNotification(context);
    } catch (error) {
      console.warn(`bbs1 notification permission: ${JSON.stringify(error)}`);
    }
    return await NotificationPublisher.isEnabled();
  }

  static async publish(
    latest: LatestNotification,
    unread: number,
    targetURL: string
  ): Promise<void> {
    let sender = (latest.sender ?? '').trim();
    let content = (latest.content ?? '').trim();
    let kind = (latest.kind_label ?? '通知').trim();
    let body = content;
    if (sender.length > 0 && sender !== '系统') {
      body = `${sender}：${content}`;
    }
    if (body.length === 0) {
      body = `你有 ${unread} 条未读通知`;
    }
    let title = kind.length === 0 || kind === '通知' ? 'bbs1.org' : `${kind} · bbs1.org`;
    let agent = await wantAgent.getWantAgent({
      wants: [
        {
          bundleName: 'org.bbs1.app',
          abilityName: 'EntryAbility',
          parameters: {
            notification_url: targetURL
          }
        }
      ],
      actionType: wantAgent.OperationType.START_ABILITY,
      requestCode: latest.id,
      actionFlags: [
        wantAgent.WantAgentFlags.UPDATE_PRESENT_FLAG
      ]
    });

    let request: notificationManager.NotificationRequest = {
      id: 4101,
      content: {
        notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
        normal: {
          title: title,
          text: body,
          additionalText: unread > 0 ? `${unread} 条未读` : ''
        }
      },
      wantAgent: agent,
      tapDismissed: true,
      showDeliveryTime: true
    };
    await notificationManager.publish(request);
  }

  static async publishTest(): Promise<void> {
    let agent = await wantAgent.getWantAgent({
      wants: [
        {
          bundleName: 'org.bbs1.app',
          abilityName: 'EntryAbility',
          parameters: {
            notification_url: BASE_URL
          }
        }
      ],
      actionType: wantAgent.OperationType.START_ABILITY,
      requestCode: 9999,
      actionFlags: [
        wantAgent.WantAgentFlags.UPDATE_PRESENT_FLAG
      ]
    });
    let request: notificationManager.NotificationRequest = {
      id: 4102,
      content: {
        notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
        normal: {
          title: 'bbs1.org',
          text: '测试通知：鸿蒙客户端通知已开启'
        }
      },
      wantAgent: agent,
      tapDismissed: true,
      showDeliveryTime: true
    };
    await notificationManager.publish(request);
  }
}
