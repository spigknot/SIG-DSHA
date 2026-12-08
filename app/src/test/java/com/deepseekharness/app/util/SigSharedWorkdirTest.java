package com.deepseekharness.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/** SIG compartilhado: default, canonical, permissão fail-closed, sem substituição silenciosa. */
public class SigSharedWorkdirTest {
  @Test
  public void defaultWorkdirIsSigSharedRoot() {
    assertEquals("/storage/emulated/0/Projetos", Constants.DEFAULT_WORKDIR);
    assertEquals("/storage/emulated/0/Projetos", SigSharedWorkdir.SHARED_CANONICAL);
  }

  @Test
  public void aliasCanonicalizesWithoutNewLocation() {
    assertEquals(
        "/storage/emulated/0/Projetos", SigSharedWorkdir.canonicalize("/sdcard/Projetos"));
    assertEquals(
        "/storage/emulated/0/Projetos", SigSharedWorkdir.canonicalize("/storage/emulated/0/Projetos/"));
    assertEquals("/storage/emulated/0/Projetos", SigSharedWorkdir.canonicalize(null));
    assertEquals("/storage/emulated/0/Projetos", SigSharedWorkdir.canonicalize("   "));
    assertEquals("/root/meu", SigSharedWorkdir.canonicalize("/root/meu"));
    assertEquals("/root/meu", SigSharedWorkdir.canonicalize("/root/meu/"));
  }

  @Test
  public void sharedRequiresPermissionFailClosed() {
    assertTrue(SigSharedWorkdir.isShared("/storage/emulated/0/Projetos"));
    assertTrue(SigSharedWorkdir.isShared("/sdcard/Projetos"));
    assertTrue(SigSharedWorkdir.isShared("/storage/emulated/0/Projetos/sub"));
    assertTrue(SigSharedWorkdir.isShared("/sdcard/qualquer"));
    assertTrue(SigSharedWorkdir.needsPermission("/storage/emulated/0/Projetos", false));
    assertTrue(SigSharedWorkdir.needsPermission("/sdcard/Projetos", false));
    assertFalse(SigSharedWorkdir.needsPermission("/storage/emulated/0/Projetos", true));
    assertFalse(SigSharedWorkdir.needsPermission("/root/deepseek-harness", false));
    assertFalse(SigSharedWorkdir.needsPermission("/root/custom", false));
  }

  @Test
  public void existingChoicesPreserved() {
    assertEquals(
        SigSharedWorkdir.Decision.KEEP_EXISTING,
        SigSharedWorkdir.resolve("/root/deepseek-harness", true, true).decision);
    assertEquals(
        "/root/deepseek-harness",
        SigSharedWorkdir.resolve("/root/deepseek-harness", true, true).workdir);
    assertEquals(
        SigSharedWorkdir.Decision.KEEP_EXISTING,
        SigSharedWorkdir.resolve("/root/custom", true, false).decision);
    assertEquals(
        "/storage/emulated/0/Projetos",
        SigSharedWorkdir.resolve(null, true, true).workdir);
  }

  @Test
  public void noSilentPrivateSubstitutionOrDelete() {
    var sharedDenied =
        SigSharedWorkdir.resolve("/storage/emulated/0/Projetos", true, false);
    assertEquals(SigSharedWorkdir.Decision.NEED_PERMISSION, sharedDenied.decision);
    // Nunca cai para privado em silêncio quando a entrada era compartilhada.
    assertEquals("/storage/emulated/0/Projetos", sharedDenied.workdir);
    assertFalse(sharedDenied.workdir.startsWith("/root/"));
    var sharedGranted =
        SigSharedWorkdir.resolve("/storage/emulated/0/Projetos", true, true);
    assertEquals(SigSharedWorkdir.Decision.USE_SHARED, sharedGranted.decision);
    assertEquals("/storage/emulated/0/Projetos", sharedGranted.workdir);
    // Reset de ambiente nunca vai para compartilhado (segredos ficam no privado).
    assertEquals(
        "/root/deepseek-harness", SigSharedWorkdir.privateEnvWorkspace("/storage/emulated/0/Projetos"));
    assertEquals(
        "/root/meu", SigSharedWorkdir.privateEnvWorkspace("/root/meu"));
  }
}
