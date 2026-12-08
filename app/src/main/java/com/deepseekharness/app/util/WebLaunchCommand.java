package com.deepseekharness.app.util;

/** The exact Web shell preamble, with a captured launch generation and no credentials in argv. */
public final class WebLaunchCommand {
  private WebLaunchCommand() {}

  public static String build(
      boolean confirmShell, String language, String profile, int listenPort, long generation) {
    return build(confirmShell, language, profile, listenPort, generation, "/root");
  }

  /**
   * Guest cwd real do processo DSH (não só pwd decorativo): novos chats adotam este diretório.
   * Compartilhado canônico cria SÓ a pasta Projetos (pai verificado, sem -p, com gate de env do
   * host); qualquer cd falha com fatal, nunca com fallback silencioso para outro lugar.
   */
  public static String build(
      boolean confirmShell,
      String language,
      String profile,
      int listenPort,
      long generation,
      String workdir) {
    if (listenPort < 0 || listenPort > 65535 || generation < 0)
      throw new IllegalArgumentException("WEB_LAUNCH_IDENTITY");
    String dir = SigSharedWorkdir.canonicalize(workdir);
    if (dir.isEmpty()
        || !dir.startsWith("/")
        || dir.indexOf('\0') >= 0
        || dir.indexOf('\n') >= 0
        || dir.length() > 4096) throw new IllegalArgumentException("WEB_LAUNCH_WORKDIR");
    String cd;
    if (SigSharedWorkdir.SHARED_CANONICAL.equals(dir)) {
      cd =
          "[ \"${DSHA_SHARED_WORKDIR-}\" = 1 ] || exit 78; "
              + "[ -d /storage/emulated/0 ] || exit 78; "
              + "[ -d "
              + ShellQuote.arg(dir)
              + " ] || mkdir -m 0700 "
              + ShellQuote.arg(dir)
              + " || exit 78; "
              + "cd "
              + ShellQuote.arg(dir)
              + " || exit 78";
    } else {
      cd = "cd " + ShellQuote.arg(dir) + " || exit 78";
    }
    return "export PATH=\"/root/dsh-bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin${PATH:+:$PATH}\" && "
        + "export DSH_HOME=/root/.dsh && "
        + "export DSHA_WORKSPACE_DOCUMENTS=/root/Documents && "
        + "export DSH_PERMISSION_MODE="
        + ShellQuote.arg(PermissionMode.DEFAULT)
        + " && "
        + "export DSH_CONFIRM="
        + (confirmShell ? "1" : "0")
        + " && "
        + "export BROWSER=true && "
        + "export DSHA_PRELOAD_PREVIOUS=\"${NODE_OPTIONS-}\" && "
        + "export NODE_OPTIONS=\"--import=/root/.dsh/startup-observer.cjs ${NODE_OPTIONS-}\" && "
        + "export DSHA_UI_LANGUAGE="
        + ShellQuote.arg(language)
        + " && "
        + "export DSHA_STARTUP_PROFILE="
        + ShellQuote.arg(profile)
        + " && "
        + "export DSHA_WEB_GENERATION="
        + generation
        + " && "
        + cd
        + " && rm -f "
        + WebProcSel.IDENTITY_WEB
        + "; echo $$ > "
        + WebProcSel.PID_WEB
        + " 2>/dev/null; "
        + "[ ! -e "
        + WebProcSel.STOP_SENTINEL
        + " ] || exit 0; "
        + DshEntrypoint.exec()
        + " "
        + ("web".equals(profile) ? "web" : "--profile " + ShellQuote.arg(profile))
        + " --no-open --host 127.0.0.1 --port "
        + listenPort;
  }
}
