package sbodyswapchallenge.bodySwapChallenge;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class BodySwapChallenge extends JavaPlugin implements Listener {
    private static final int MIN_PLAYERS = 2;
    private static final int MAX_PLAYERS = 10;

    private boolean isRunning = false;
    private Set<Player> players = new HashSet<>();
    private long swapInterval; // 초 단위
    private long lastSwapTime;
    private double mobSpawnChance;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        swapInterval = getConfig().getInt("swap-interval", 5) * 60L;
        mobSpawnChance = getConfig().getDouble("random-events.mob-spawn-chance", 0.2);
        getServer().getPluginManager().registerEvents(this, this);
        getCommand("bodyswap").setTabCompleter(new BodySwapTabCompleter(this));

        // 주기적 교체 및 쿨타임/카운트다운
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!isRunning) return;

                long currentTime = System.currentTimeMillis() / 1000;
                long elapsed = currentTime - lastSwapTime;
                long remaining = swapInterval - elapsed;

                // ActionBar 쿨타임 표시
                String message = String.format("§a다음 교체: %d분 %d초", remaining / 60, remaining % 60);
                for (Player player : players) {
                    if (player.isOnline()) {
                        player.sendActionBar(message);
                    }
                }

                // 카운트다운 표시
                if (remaining == 60 || remaining == 30 || (remaining <= 5 && remaining >= 1)) {
                    Bukkit.broadcastMessage("§c상태 교체까지 " + remaining + "초 남았습니다!");
                }

                // 상태 교체
                if (elapsed >= swapInterval) {
                    swapPlayerStates();
                    lastSwapTime = currentTime;
                    Bukkit.broadcastMessage("§a다음 교체까지 " + swapInterval / 60 + "분 남았습니다!");
                }
            }
        }.runTaskTimer(this, 0L, 20L);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!isRunning || players.size() >= MAX_PLAYERS) return;

        Player player = event.getPlayer();
        players.add(player);
        player.sendMessage("§aBodySwapChallenge에 자동 참가했습니다!");
        Bukkit.broadcastMessage("§a" + player.getName() + "가 챌린지에 참가했습니다! 현재 " + players.size() + "명");
    }

    private void swapPlayerStates() {
        List<Player> onlinePlayers = players.stream()
                .filter(Player::isOnline)
                .toList();

        if (onlinePlayers.size() < MIN_PLAYERS) {
            Bukkit.broadcastMessage("§c온라인 플레이어가 2명 미만이어서 교체를 건너뜁니다!");
            return;
        }

        // 플레이어 상태 저장
        List<PlayerData> playerDataList = new ArrayList<>();
        for (Player player : onlinePlayers) {
            playerDataList.add(new PlayerData(
                    player,
                    player.getLocation(),
                    player.getInventory().getContents(),
                    player.getHealth(),
                    player.getExp(),
                    player.getLevel(),
                    new ArrayList<>(player.getActivePotionEffects()),
                    player.getFoodLevel(),
                    player.getSaturation(),
                    player.getFireTicks()
            ));
        }

        // 플레이어 쌍 섞기
        List<Player> targets = new ArrayList<>(onlinePlayers);
        Collections.shuffle(targets, new Random());

        // 상태 교체
        for (int i = 0; i < onlinePlayers.size(); i++) {
            Player p1 = onlinePlayers.get(i);
            int targetIndex = i;
            while (targets.get(targetIndex) == p1 && onlinePlayers.size() > 1) {
                targetIndex = (targetIndex + 1) % onlinePlayers.size();
            }
            Player p2 = targets.get(targetIndex);

            PlayerData data1 = playerDataList.get(onlinePlayers.indexOf(p1));
            PlayerData data2 = playerDataList.get(onlinePlayers.indexOf(p2));

            try {
                // 위치 교체
                p1.teleport(data2.location);
                p2.teleport(data1.location);

                // 인벤토리 교체
                p1.getInventory().clear();
                p2.getInventory().clear();
                p1.getInventory().setContents(data2.inventory);
                p2.getInventory().setContents(data1.inventory);

                // 체력 교체
                double health1 = Math.min(data2.health, p1.getMaxHealth());
                double health2 = Math.min(data1.health, p2.getMaxHealth());
                p1.setHealth(health1 > 0 ? health1 : p1.getMaxHealth());
                p2.setHealth(health2 > 0 ? health2 : p2.getMaxHealth());

                // 경험치 교체
                p1.setExp(data2.exp);
                p2.setExp(data1.exp);
                p1.setLevel(data2.level);
                p2.setLevel(data1.level);

                // 포션 효과 교체
                p1.getActivePotionEffects().forEach(effect -> p1.removePotionEffect(effect.getType()));
                p2.getActivePotionEffects().forEach(effect -> p2.removePotionEffect(effect.getType()));
                data2.effects.forEach(p1::addPotionEffect);
                data1.effects.forEach(p2::addPotionEffect);

                // 배고픔 및 포화도 교체
                p1.setFoodLevel(data2.foodLevel);
                p2.setFoodLevel(data1.foodLevel);
                p1.setSaturation(data2.saturation);
                p2.setSaturation(data1.saturation);

                // 불 상태 교체
                p1.setFireTicks(data2.fireTicks);
                p2.setFireTicks(data1.fireTicks);

                // 메시지 전송
                p1.sendMessage("§c상태가 바뀌었습니다! 당신은 이제 " + p2.getName() + "의 상태를 가집니다!");

                // 몹 소환
                if (new Random().nextDouble() < mobSpawnChance) {
                    p1.getWorld().spawnEntity(p1.getLocation(), org.bukkit.entity.EntityType.ZOMBIE);
                    p1.sendMessage("§4몹이 소환되었습니다!");
                }
            } catch (Exception e) {
                getLogger().severe("Error swapping states for " + p1.getName() + " and " + p2.getName() + ": " + e.getMessage());
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!cmd.getName().equalsIgnoreCase("bodyswap")) return false;
        if (!sender.hasPermission("bodyswap.admin")) {
            sender.sendMessage("§c권한이 없습니다!");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§e사용법: /bodyswap [start|stop|reload] [<player>]");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (isRunning) {
                    sender.sendMessage("§c이미 챌린지가 진행 중입니다!");
                    return true;
                }
                if (args.length > 1) {
                    Player target = Bukkit.getPlayer(args[1]);
                    if (target == null) {
                        sender.sendMessage("§c유효한 플레이어가 아닙니다!");
                        return true;
                    }
                    if (players.size() >= MAX_PLAYERS) {
                        sender.sendMessage("§c최대 인원(" + MAX_PLAYERS + "명)에 도달했습니다!");
                        return true;
                    }
                    if (!players.add(target)) {
                        sender.sendMessage("§c이미 참가한 플레이어입니다!");
                        return true;
                    }
                    sender.sendMessage("§a" + target.getName() + "가 챌린지에 추가되었습니다!");
                }
                if (players.size() < MIN_PLAYERS) {
                    sender.sendMessage("§c최소 " + MIN_PLAYERS + "명의 플레이어가 필요합니다!");
                    return true;
                }
                isRunning = true;
                lastSwapTime = System.currentTimeMillis() / 1000;
                Bukkit.broadcastMessage("§aBodySwapChallenge 시작! " + players.size() + "명의 플레이어가 참여 중입니다.");
            }
            case "stop" -> {
                if (!isRunning) {
                    sender.sendMessage("§c챌린지가 진행 중이 아닙니다!");
                    return true;
                }
                isRunning = false;
                players.clear();
                Bukkit.broadcastMessage("§cBodySwapChallenge 종료!");
            }
            case "reload" -> {
                reloadConfig();
                swapInterval = getConfig().getInt("swap-interval", 5) * 60L;
                mobSpawnChance = getConfig().getDouble("random-events.mob-spawn-chance", 0.2);
                sender.sendMessage("§a설정이 리로드되었습니다! 교체 간격: " + swapInterval / 60 + "분");
            }
            default -> sender.sendMessage("§e사용법: /bodyswap [start|stop|reload] [<player>]");
        }
        return true;
    }

    public Set<Player> getPlayers() {
        return players;
    }

    public int getMaxPlayers() {
        return MAX_PLAYERS;
    }

    private static class PlayerData {
        Player player;
        Location location;
        ItemStack[] inventory;
        double health;
        float exp;
        int level;
        List<PotionEffect> effects;
        int foodLevel;
        float saturation;
        int fireTicks;

        PlayerData(Player player, Location location, ItemStack[] inventory, double health, float exp, int level,
                   List<PotionEffect> effects, int foodLevel, float saturation, int fireTicks) {
            this.player = player;
            this.location = location;
            this.inventory = inventory;
            this.health = health;
            this.exp = exp;
            this.level = level;
            this.effects = effects;
            this.foodLevel = foodLevel;
            this.saturation = saturation;
            this.fireTicks = fireTicks;
        }
    }
}