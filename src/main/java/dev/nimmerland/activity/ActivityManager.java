package dev.nimmerland.activity;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;
import java.time.*;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod("nimmerland_activity")
public class ActivityManager {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath = FMLPaths.CONFIGDIR.get().resolve("nimmerland-activity.json");
    private Config config = new Config();
    private final Map<String,Long> activity = new HashMap<>();
    private Path dataPath;
    /** Stored instead of a time once a player was cleaned up, so that they start fresh if they are whitelisted again. */
    private static final long REMOVED=-1L;
    private boolean ready;
    private long nextCheck;
    static class Config {
        boolean automaticCleanup = false;
        int inactivityDays = 30;
        int checkIntervalHours = 24;
        int newPlayerGraceDays = 30;
        boolean exemptOperators = true;
        Set<String> exemptPlayers = new HashSet<>();
    }
    public ActivityManager() {
        NeoForge.EVENT_BUS.addListener(this::start);
        NeoForge.EVENT_BUS.addListener(this::stop);
        NeoForge.EVENT_BUS.addListener(this::login);
        NeoForge.EVENT_BUS.addListener(this::logout);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::commands);
    }
    private void write(Path path, Object value) throws Exception {
        Files.createDirectories(path.getParent());
        Path tmp = path.resolveSibling(path.getFileName()+".tmp");
        Files.writeString(tmp, JSON.toJson(value));
        try { Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException e) { Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING); }
    }
    private void loadConfig() throws Exception {
        Config c = Files.exists(configPath) ? JSON.fromJson(Files.readString(configPath),Config.class) : new Config();
        if(c==null || c.inactivityDays<1 || c.checkIntervalHours<1 || c.newPlayerGraceDays<1 || c.exemptPlayers==null) throw new IllegalArgumentException("Invalid activity configuration");
        config=c;
        if(!Files.exists(configPath)) write(configPath,c);
    }
    private void start(ServerStartedEvent e) {
        ready=false; activity.clear();
        try {
            loadConfig();
            dataPath=e.getServer().getWorldPath(LevelResource.ROOT).resolve("data/nimmerland-activity.json");
            if(Files.exists(dataPath)) {
                JsonObject obj=JsonParser.parseString(Files.readString(dataPath)).getAsJsonObject();
                for(var entry:obj.entrySet()) activity.put(entry.getKey(),entry.getValue().getAsLong());
            }
            ready=true; seed(e.getServer()); save();
            nextCheck=System.currentTimeMillis()+60000;
        } catch(Exception ex) { ready=false; LOG.error("Activity manager disabled: cannot load records",ex); }
    }
    private void save() {
        if(!ready) return;
        try { write(dataPath,activity); }
        catch(Exception ex) { ready=false; LOG.error("Activity manager disabled: cannot save records",ex); }
    }
    private void stop(ServerStoppingEvent e) {
        if(ready) { for(var p:e.getServer().getPlayerList().getPlayers()) activity.put(p.getUUID().toString(),System.currentTimeMillis()); save(); }
        ready=false;
    }
    private void login(PlayerEvent.PlayerLoggedInEvent e) { record(e.getEntity()); }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e) { record(e.getEntity()); }
    private void record(net.minecraft.world.entity.player.Player p) {
        if(ready && p instanceof net.minecraft.server.level.ServerPlayer) { activity.put(p.getUUID().toString(),System.currentTimeMillis()); save(); }
    }
    private List<GameProfile> profiles(MinecraftServer s) {
        // The whitelist already knows every UUID. Asking the profile cache by name instead would look up
        // forgotten names at Mojang and freeze the server meanwhile, and it would miss renamed players.
        List<GameProfile> result=new ArrayList<>();
        for(var entry:s.getPlayerList().getWhiteList().getEntries()) {
            GameProfile profile=entry.getUser();
            if(profile!=null) result.add(profile);
        }
        return result;
    }
    private void seed(MinecraftServer s) {
        long now=System.currentTimeMillis();
        for(GameProfile p:profiles(s)) {
            String id=p.getId().toString();
            if(activity.getOrDefault(id,0L)==REMOVED) activity.put(id,now);
            else if(!activity.containsKey(id)) {
                Path file=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat");
                long time=now;
                try { if(Files.exists(file)) time=Files.getLastModifiedTime(file).toMillis(); } catch(Exception ex) { LOG.warn("Cannot read player timestamp {}",id); }
                activity.put(id,time);
            }
        }
    }
    private boolean eligible(MinecraftServer s,GameProfile p,int days) {
        String id=p.getId().toString();
        if(s.getPlayerList().getPlayer(p.getId())!=null) return false;
        if(config.exemptOperators && s.getPlayerList().isOp(p)) return false;
        if(config.exemptPlayers.stream().anyMatch(x->x.equalsIgnoreCase(p.getName())||x.equalsIgnoreCase(id))) return false;
        Path file=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat");
        int threshold=Files.exists(file)?days:Math.max(days,config.newPlayerGraceDays);
        return System.currentTimeMillis()-activity.getOrDefault(id,System.currentTimeMillis())>=Duration.ofDays(threshold).toMillis();
    }
    private List<GameProfile> candidates(MinecraftServer s,int days) {
        if(!ready) throw new IllegalStateException("Activity records unavailable");
        seed(s); save();
        if(!ready) throw new IllegalStateException("Activity records cannot be saved");
        return profiles(s).stream().filter(p->eligible(s,p,days)).toList();
    }
    private int cleanup(MinecraftServer s) throws Exception {
        var list=candidates(s,config.inactivityDays);
        if(list.isEmpty()) return 0;
        Path original=Path.of("whitelist.json").toAbsolutePath();
        Path backup=dataPath.getParent().resolve("activity-backups").resolve("whitelist-"+System.currentTimeMillis()+".json");
        Files.createDirectories(backup.getParent());
        Files.copy(original,backup);
        int count=0;
        for(GameProfile p:list) {
            if(!eligible(s,p,config.inactivityDays)) continue;
            s.getPlayerList().getWhiteList().remove(p);
            activity.put(p.getId().toString(),REMOVED);
            LOG.info("Activity cleanup removed {} ({}) from whitelist",p.getName(),p.getId());
            count++;
        }
        s.getPlayerList().getWhiteList().save();
        save();
        return count;
    }
    private void tick(ServerTickEvent.Post e) {
        if(!ready || System.currentTimeMillis()<nextCheck) return;
        nextCheck=System.currentTimeMillis()+Duration.ofHours(config.checkIntervalHours).toMillis();
        try { seed(e.getServer()); save(); if(ready && config.automaticCleanup) cleanup(e.getServer()); }
        catch(Exception ex) { LOG.error("Activity cleanup failed",ex); }
    }
    private int check(CommandSourceStack src,int days) {
        try {
            var list=candidates(src.getServer(),days);
            src.sendSuccess(()->Component.literal("Nimmerland Activity: "+list.size()+" eligible players ("+days+" days)"),false);
            for(GameProfile p:list) {
                long age=Duration.ofMillis(System.currentTimeMillis()-activity.get(p.getId().toString())).toDays();
                src.sendSuccess(()->Component.literal(p.getName()+" - "+age+" days inactive"),false);
            }
            return list.size();
        } catch(Exception ex) { src.sendFailure(Component.literal(ex.getMessage())); return 0; }
    }
    private int remove(CommandSourceStack src) {
        try { int n=cleanup(src.getServer()); src.sendSuccess(()->Component.literal("Removed "+n+" inactive whitelist entries."),true); return n; }
        catch(Exception ex) { src.sendFailure(Component.literal("Cleanup failed: "+ex.getMessage())); return 0; }
    }
    private int exempt(CommandSourceStack src,String name,boolean add) {
        try { if(add) config.exemptPlayers.add(name); else config.exemptPlayers.removeIf(x->x.equalsIgnoreCase(name)); write(configPath,config); src.sendSuccess(()->Component.literal("Exemption updated: "+name),true); return 1; }
        catch(Exception ex) { src.sendFailure(Component.literal(ex.getMessage())); return 0; }
    }
    private int info(CommandSourceStack src,String name) {
        if(!ready) { src.sendFailure(Component.literal("Activity records unavailable")); return 0; }
        seed(src.getServer()); save();
        for(GameProfile p:profiles(src.getServer())) if(p.getName().equalsIgnoreCase(name)) {
            long t=activity.getOrDefault(p.getId().toString(),0L);
            src.sendSuccess(()->Component.literal(p.getName()+": last recorded activity "+Instant.ofEpochMilli(t)),false); return 1;
        }
        src.sendFailure(Component.literal("Player not found on whitelist")); return 0;
    }
    private void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("activity").requires(s->s.hasPermission(3))
            .then(Commands.literal("check").executes(c->check(c.getSource(),config.inactivityDays))
                .then(Commands.argument("days",IntegerArgumentType.integer(1,36500)).executes(c->check(c.getSource(),IntegerArgumentType.getInteger(c,"days")))))
            .then(Commands.literal("info").then(Commands.argument("player",StringArgumentType.word()).executes(c->info(c.getSource(),StringArgumentType.getString(c,"player")))))
            .then(Commands.literal("cleanup").executes(c->check(c.getSource(),config.inactivityDays))
                .then(Commands.literal("confirm").executes(c->remove(c.getSource()))))
            .then(Commands.literal("exempt")
                .then(Commands.literal("add").then(Commands.argument("player",StringArgumentType.word()).executes(c->exempt(c.getSource(),StringArgumentType.getString(c,"player"),true))))
                .then(Commands.literal("remove").then(Commands.argument("player",StringArgumentType.word()).executes(c->exempt(c.getSource(),StringArgumentType.getString(c,"player"),false))))
                .then(Commands.literal("list").executes(c->{c.getSource().sendSuccess(()->Component.literal("Exempt: "+String.join(", ",config.exemptPlayers)),false);return 1;})))
            .then(Commands.literal("reload").executes(c->{try{loadConfig();nextCheck=System.currentTimeMillis()+60000;c.getSource().sendSuccess(()->Component.literal("Activity configuration reloaded"),true);return 1;}catch(Exception ex){c.getSource().sendFailure(Component.literal(ex.getMessage()));return 0;}})));
    }
}
