# SIG Projetos compartilhado — default `/storage/emulated/0/Projetos`, guest correto, bind preservador, permissão mediada

Estado: **design-first, implementação TDD neste worktree (`sig/projetos`)**. Escopo só workspace Projetos; **não altera Controle nem aparelho** (sem ADB, sem boot/watchdog, sem varredura de `/sdcard`).

## 1. Evidência SIG-Harness (somente leitura)

- `Prefs.DEFAULT_CWD = "/storage/emulated/0/Projetos"`; `migrate()` só migra quando ausente ou igual ao home antigo do Termux (`/data/data/com.termux/files/home`); escolha existente é preservada.
- `bootstrap.sh`: `[ -d "$cwd" ] && [ -x "$cwd" ] || cwd="$HOME"` — fallback para `$HOME` com motivo (não diretório / não executável).
- `sig-bridge.mjs`: `webCwd = existsSync(conf.cwd) ? conf.cwd : HOME`; se diferente, loga `[web] cwd ausente, usando HOME`. Sem deleção.
- `MainActivity`: permissão `RUN_COMMAND` mediada com `requestPermissions`; se negada, `failStart("Permissão do Termux necessária", ...)` + diálogo “Configurar o Termux” com copiar-e-abrir. Nada silencioso.

## 2. Decisões (trade-offs)

- **Default canônico = `/storage/emulated/0/Projetos` (host e guest).** Motivo: mesma string do SIG; binds já mapeiam host `/storage/emulated/0` para guest `/sdcard` **e** `/storage/emulated/0` (`ContainerRuntime.binds`), então o guest correto é a mesma string — sem alias improvisado, sem usar outro lugar por acidente.
  - Alias reconhecido como mesma escolha: `/sdcard/Projetos` → canonicaliza para o canônico. Não cria pasta alternativa.
- **Preservar escolhas/dados, sem migração silenciosa.**
  - `ConfigStore.getWorkdir()` continua “armazenado-ou-default”: só quem nunca teve chave ganha o novo default. Valor existente (`/root/...`, custom, ou já compartilhado) é mantido byte a byte. Sem `migrate()` que reescreva.
  - Backup/import só toca `workdir` quando o JSON tem o campo; fora isso mantém.
  - Manutenção externa só desvincula referência privada; nunca percorre, sobrescreve ou apaga conteúdo compartilhado.
- **Permissão mediada, nunca fallback silencioso para privado.**
  - `StorageAccess.granted()` é o único判据 (já usado por `binds()` e pelo `WebPreviewActivity` picker).
  - Novo puro `SigSharedWorkdir.needsPermission(stored, granted)`: compartilhado sem grant → `NEED_PERMISSION`. Chamador deve exibir mediação explícita (página “Device grants” / `PermissionCards` storage, mesmo texto “não obteve acesso…”). Proibido cair para `/root/...` em silêncio ou usar outro lugar.
- **Segredos ficam no privado (sem vazar para compartilhado).**
  - `NativeConfigurationReset.normalizeWorkspace` continua rejeitando `/sdcard` e `/storage/...` (vacina `invalidWorkspaceAndTamperedMappingCannotMoveFiles` intacta). Compartilhado nunca vira destino de `.env`.
  - `HostConfigService.reset()`: se `workdir` é compartilhado, o reset de ambiente usa o workspace privado explícito `/root/deepseek-harness` e a mensagem de retorno declara isso (“workdir compartilhado preservado; ambiente resetado no privado; nenhum arquivo compartilhado tocado”). Registro da operação guarda o workspace privado (formato inalterado); a mensagem é a mediação explícita — não é substituição silenciosa.
- **Binds inalterados, mas travados por teste.**
  - `ContainerRuntime.binds(true)` continua com `/dev /proc /sys /system /apex /fd` + `/storage/emulated/0→/sdcard` e `→/storage/emulated/0`; `binds(false)` sem `/sdcard`. `UserDataBindings` continua só com dado privado + `/run/dsha-rc1-state`. Nenhum bind novo; nenhum delete.

## 3. O que muda neste commit (mínimo)

1. `util/Constants.DEFAULT_WORKDIR`: `/root/deepseek-harness` → `/storage/emulated/0/Projetos`.
2. Novo puro `util/SigSharedWorkdir` (zero import Android) + `SigSharedWorkdirTest` (RED→GREEN).
3. `core/HostConfigService.reset()`: branch explícito para workdir compartilhado (privado para `.env` + mensagem explícita). Sem tocar boot/watchdog/Controle/aparelho.
4. `ui/WorkspaceFilesActivity`: sem fallback silencioso para `linux/ubuntu/root`; se `forGuestDirectory` falhar, mantém diretório anterior/restaurado ou `root` com aviso explícito; se compartilhado sem permissão, exibe `NEED_PERMISSION` em vez de carregar privado.

Fora disso: sem travessia de `/sdcard`, sem criação/deleção de pasta compartilhada, sem probe no aparelho.

## 4. RED (testes que devem falhar antes)

- `defaultWorkdirIsSigSharedRoot`: `Constants.DEFAULT_WORKDIR == "/storage/emulated/0/Projetos"`.
- `aliasCanonicalizesWithoutNewLocation`: `/sdcard/Projetos` → canônico; blank/null → canônico; trailing `/` normalizado; custom preservado.
- `sharedRequiresPermissionFailClosed`: compartilhado + `granted=false` → `NEED_PERMISSION`, nunca `USE_PRIVATE`; com `granted=true` → `USE_SHARED`.
- `existingChoicesPreserved`: `/root/...` e custom nunca viram compartilhado; `needsPermission=false` para privado.
- `noSilentPrivateSubstitutionOrDelete`: resolver nunca retorna caminho privado quando a entrada era compartilhada; nenhuma chamada cria/apaga (puro, sem FS).

## 5. GREEN + aceitação

- Implementar `SigSharedWorkdir` mínimo para passar o RED; trocar o default; branches explícitos acima.
- Não rodar Gradle aqui (líder faz build). Evidência: commit SHA + lista de testes; build/lint/testes pelo líder.
- Riscos conhecidos: `resetConfig` com default compartilhado usa privado para `.env` (declarado); `WorkspaceFilesActivity` com compartilhado sem permissão mostra mediação em vez de conteúdo; DocumentsProvider continua só privado (compartilhado via gerenciador do sistema, sem skeleton).

## 6. Fora de escopo (não fazer)

- Boot/watchdog, portas 3080/3090, Controle, aparelho, varredura de `/sdcard`, criação/deleção de `/storage/.../Projetos`, migração automática de workdir existente.
