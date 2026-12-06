import { common } from '@kit.AbilityKit';
import { webview } from '@kit.ArkWeb';
import { NotificationApi } from '../notifications/NotificationApi';
import { NotificationNavigation } from '../notifications/NotificationNavigation';
import { NotificationScheduler } from '../notifications/NotificationScheduler';
import { NotificationPublisher } from '../notifications/NotificationPublisher';
import { NotificationSettingsPage } from './NotificationSettings';
import { BASE_URL } from '../notifications/NotificationTypes';
import { WebCookieBridge } from '../notifications/WebCookieBridge';

class Bbs1Bridge {
  root: boolean = false;

  setRoot(root: boolean): boolean {
    this.root = root;
    return true;
  }
}

@Entry
@Component
struct Index {
  private controller: webview.WebviewController = new webview.WebviewController();
  private bridge: Bbs1Bridge = new Bbs1Bridge();
  @State selectedTab: number = 0;
  private webReady: boolean = false;
  private queuedUrl: string = '';
  private notificationCallback = (url: string): void => {
    this.openNotificationUrl(url);
  };

  aboutToAppear(): void {
    let context = getContext(this) as common.UIAbilityContext;
    context.eventHub.on('bbs1NotificationUrl', this.notificationCallback);
    this.queuedUrl = NotificationNavigation.take();
    NotificationScheduler.schedule(context).catch((error: Object) => {
      console.warn(`bbs1 schedule: ${JSON.stringify(error)}`);
    });
    NotificationPublisher.requestPermission(context).catch((error: Object) => {
      console.warn(`bbs1 permission: ${JSON.stringify(error)}`);
    });
    WebCookieBridge.capture(context).then(() => {
      return NotificationApi.check(context, true);
    }).catch((error: Object) => {
      console.warn(`bbs1 initial check: ${JSON.stringify(error)}`);
    });
  }

  aboutToDisappear(): void {
    let context = getContext(this) as common.UIAbilityContext;
    context.eventHub.off('bbs1NotificationUrl', this.notificationCallback);
  }

  onPageShow(): void {
    let context = getContext(this) as common.UIAbilityContext;
    let pending = NotificationNavigation.take();
    if (pending.length > 0) {
      this.openNotificationUrl(pending);
    }
    NotificationScheduler.schedule(context).catch(() => {
    });
    WebCookieBridge.capture(context).then(() => {
      return NotificationApi.check(context, true);
    }).catch(() => {
    });
  }

  private openNotificationUrl(url: string): void {
    if (url.length === 0) {
      return;
    }
    this.selectedTab = 0;
    if (!this.webReady) {
      this.queuedUrl = url;
      return;
    }
    try {
      this.controller.loadUrl(url);
    } catch (error) {
      console.warn(`bbs1 open notification url: ${JSON.stringify(error)}`);
    }
  }

  onBackPress(): boolean {
    if (this.selectedTab !== 0) {
      this.selectedTab = 0;
      return true;
    }
    if (this.bridge.root) {
      return false;
    }
    try {
      if (this.controller.accessBackward()) {
        this.controller.backward();
        return true;
      }
    } catch (error) {
      console.warn(`bbs1 web back: ${JSON.stringify(error)}`);
    }
    return false;
  }

  build() {
    Tabs({ barPosition: BarPosition.End, index: this.selectedTab }) {
      TabContent() {
        Stack({ alignContent: Alignment.TopEnd }) {
          Web({ src: BASE_URL, controller: this.controller })
            .javaScriptAccess(true)
            .domStorageAccess(true)
            .fileAccess(false)
            .javaScriptProxy({
              object: this.bridge,
              name: 'Bbs1Native',
              methodList: ['setRoot'],
              controller: this.controller
            })
            .onControllerAttached(() => {
              this.webReady = true;
              let pending = this.queuedUrl.length > 0
                ? this.queuedUrl
                : NotificationNavigation.take();
              this.queuedUrl = '';
              this.openNotificationUrl(pending);
            })
            .onPageEnd(() => {
              let context = getContext(this) as common.UIAbilityContext;
              WebCookieBridge.capture(context, true).then(() => {
                return NotificationApi.check(context, true);
              }).catch((error: Object) => {
                console.warn(`bbs1 page check: ${JSON.stringify(error)}`);
              });
            })
            .width('100%')
            .height('100%')
        }
        .width('100%')
        .height('100%')
      }
      .tabBar('论坛')

      TabContent() {
        NotificationSettingsPage()
      }
      .tabBar('通知设置')
    }
    .barHeight(56)
    .onChange((index: number) => {
      this.selectedTab = index;
    })
    .width('100%')
    .height('100%')
  }
}
