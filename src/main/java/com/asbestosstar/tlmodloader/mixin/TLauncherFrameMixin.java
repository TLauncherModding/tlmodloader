package com.asbestosstar.tlmodloader.mixin;

import com.asbestosstar.tlmodloader.api.TLMenu;
import javax.swing.JFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.tlauncher.tlauncher.configuration.Configuration;
import org.tlauncher.tlauncher.ui.TLauncherFrame;

@Mixin(value = TLauncherFrame.class, remap = false)
abstract class TLauncherFrameMixin {
	@Shadow public abstract Configuration getConfiguration();

	@Inject(method = "<init>", at = @At("RETURN"))
	private void tlmodloader$installMenu(CallbackInfo callback) {
		TLMenu.updateLauncherMenu((JFrame) (Object) this, getConfiguration().getLocale());
	}

	@Inject(method = "setUILocale", at = @At("RETURN"))
	private void tlmodloader$updateMenuLocale(CallbackInfo callback) {
		TLMenu.updateLauncherMenu((JFrame) (Object) this, getConfiguration().getLocale());
	}
}
