# 外置纹理练习

这次只练习修改 [PanelUiResources.java](src/client/java/com/kuilunfuzhe/monvhua/renderer/commandpanel/PanelUiResources.java)，让指令面板在成功加载时把配置目录也写进日志。

1. 打开该文件，在 `reload` 方法中搜索 `Panel UI resources loaded`。
2. 在日志字符串末尾加上 ` Panel UI resources loaded`，在最后一个参数 `images.size()` 后加一个参数 `ExternalTextures.directory().resolve(FOLDER)`。新增的 `{}` 会显示这个目录。保存文件。
3. 从项目根目录运行 `.\gradlew.bat runClient`。客户端打开后，在 `run\logs\latest.log` 搜索 `Panel UI resources loaded`，确认同一行出现 `run\config\monvhua\textures\command_panel_ui_and_text`。

本次迁移已经完成。客户端从当前游戏实例的 `config\monvhua\textures\command_panel_ui_and_text` 读取面板，从 `config\monvhua\textures\emotion` 读取表情。开发环境的实例目录是项目下的 `run`。如果部署到独立服务端，也要把同一份 `emotion\manifest.json` 放到服务端对应的配置目录，供服务器校验表情编号。
