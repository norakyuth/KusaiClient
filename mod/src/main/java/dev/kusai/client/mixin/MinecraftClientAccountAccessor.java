package dev.kusai.client.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** Lets KusaiClient switch the signed-in account without restarting the game. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccountAccessor {
    @Mutable @Accessor("session") void kusai$setSession(Session session);
    @Mutable @Accessor("gameProfileFuture") void kusai$setGameProfileFuture(CompletableFuture<com.mojang.authlib.yggdrasil.ProfileResult> future);
    @Mutable @Accessor("userApiService") void kusai$setUserApiService(UserApiService service);
    @Mutable @Accessor("userPropertiesFuture") void kusai$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> future);
    @Mutable @Accessor("profileKeys") void kusai$setProfileKeys(ProfileKeys keys);
    @Mutable @Accessor("socialInteractionsManager") void kusai$setSocialInteractionsManager(SocialInteractionsManager manager);
    @Accessor("abuseReportContext") void kusai$setAbuseReportContext(AbuseReportContext context);
    @Accessor("apiServices") net.minecraft.util.ApiServices kusai$getApiServices();
}
