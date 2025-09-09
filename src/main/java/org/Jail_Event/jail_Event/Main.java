package org.Jail_Event.jail_Event;

import org.bukkit.plugin.java.JavaPlugin;

public final class Main extends JavaPlugin {

    private JailManager jailManager;
    private MessageUtil msg;

    @Override
    public void onEnable() {
        // config.yml 생성(없으면) 및 로드
        saveDefaultConfig();

        // 메시지 유틸 & 감옥 매니저 초기화
        this.msg = new MessageUtil(this);
        this.jailManager = new JailManager(this, msg);

        // 리스너 등록
        getServer().getPluginManager().registerEvents(new Jail_Event(this, jailManager, msg), this);
        getServer().getPluginManager().registerEvents(new JailGuard(this, jailManager, msg), this);

        // 명령어 등록 (/감옥권)
        if (getCommand("감옥권") != null) {
            getCommand("감옥권").setExecutor(new GiveJailTicketCommand(this));
        } else {
            getLogger().severe("plugin.yml에 '감옥권' 명령어가 정의되지 않았습니다!");
        }

        getLogger().info("\u001B[32mJail_Event 실행 완료!\u001B[0m");
    }

    @Override
    public void onDisable() {
        // 서버 종료/리로드 시 수감자 정리
        if (jailManager != null) {
            jailManager.releaseAll();
        }
        getLogger().info("Jail_Event 플러그인이 비활성화되었습니다!");
    }
}
