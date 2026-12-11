# RomBridge

[English](README.md) · **Português (Brasil)** | Faça sua doação: [PayPal](https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD) · [Pix](#apoie-o-projeto)

Monta pastas compartilhadas da rede (SMB: TrueNAS, Samba, Windows) como pastas locais no
armazenamento interno de portáteis **Retroid** e **AYN** com Android, **sem root**. Emuladores,
front-ends e o GameHub enxergam os arquivos do NAS como se estivessem no aparelho, com leitura e gravação.

![Tela inicial](docs/img/01-home.png)

📖 **[Guia de configuração com imagens](docs/SETUP.pt-BR.md)**: todas as telas e opções explicadas.

## Recursos

- Vários blocos de montagem, cada um ligando uma pasta do servidor a uma pasta em `/sdcard`
- Busca de servidores na rede (mDNS `_smb._tcp` + varredura da porta 445) ou endereço manual
- Assistente em 4 etapas: servidor → acesso → pasta → destino
- Servidores salvos reaproveitados ao criar novos blocos
- Leitura e gravação (cache de escrita local) ou só leitura
- Cache local opcional por bloco (lê em pedaços para o armazenamento do aparelho), com tamanho máximo ajustável
- Limite opcional de conexões simultâneas por bloco (útil com servidores Windows)
- Montagem automática ao ligar, por bloco
- Log do rclone na tela do bloco, para diagnosticar travamentos
- Interface em português (padrão) e inglês, com troca pelo botão 🌐 da tela inicial
- Interface em tela cheia pensada para o controle: carrossel, foco pelo direcional e atalhos
  - **A** abrir · **Y** montar/desmontar · **X** editar · **Start** montar todos · **Select** desmontar todos

## Como funciona

O kernel do Android 15 (GKI) **não tem suporte a SMB/CIFS**, mas tem **FUSE**. O app embute
o [rclone](https://rclone.org), que fala SMB em espaço de usuário e monta via FUSE.

Montar exige root. Os firmwares da Retroid e da AYN trazem um serviço de sistema,
`PServerBinder` (daemon `pservice`), que executa comandos como root no namespace global. O app usa
esse serviço para rodar um script gerado por ele mesmo. O script:

1. inicia `rclone mount` do remote `m_<id>` em `/mnt/nasmount/<id>`
2. faz `mount --bind` desse ponto em `/data/media/0/<destino>`, que aparece como `/sdcard/<destino>` para todos os apps

A senha nunca é guardada em texto puro. Ela fica apenas *obscurecida* (formato do rclone) no
armazenamento privado do app.

> ⚠️ O `PServerBinder` executa qualquer comando como root e está disponível para qualquer app do aparelho.
> Isso é uma característica do firmware, não deste app. Use por sua conta e risco.

## Jogos de PC e servidores Windows

O compartilhamento de arquivos das edições cliente do Windows (Home, Pro) aceita no máximo
**20 conexões simultâneas**, e isso não muda com a opção "Máx. usuários" do compartilhamento.
O rclone abre uma conexão SMB por arquivo aberto. Jogos de PC rodando no Wine/GameHub costumam manter
dezenas de arquivos abertos (`.pak`, `.dll`), passam do limite e travam. O log do rclone mostra
*"No more connections can be made to this remote computer"*.

Para esses casos, ative no bloco:

- **Cache local** (`--vfs-cache-mode full`): a conexão só fica ocupada enquanto um trecho é baixado,
  e os acessos seguintes vêm do armazenamento do aparelho
- **Conexões simultâneas** (`--max-connections`), por exemplo 8: o rclone espera em vez de abrir conexões novas sem parar

Servidores Samba (TrueNAS, Linux) não têm esse limite, mas as mesmas duas opções ajudam em redes
Wi-Fi mesh, onde a troca de nó paralisa por alguns instantes todas as conexões abertas.

## Requisitos

- Retroid ou AYN com `PServerBinder` (testado no **Retroid Pocket G2**, Android 15). Não funciona em outros aparelhos sem esse serviço.
- Android 12+ (minSdk 31), arm64
- Compartilhamento SMB2/3 acessível na rede local

## Compilar

Requisitos: JDK 17 e Android SDK (platform 34, build-tools 34).

```powershell
# 1. baixa rclone e fusermount3 (arm64) e confere o SHA-256
scripts\fetch-binaries.ps1      # Windows
# ./scripts/fetch-binaries.sh   # Linux/macOS

# 2. aponta o SDK (ou defina ANDROID_HOME)
echo sdk.dir=C:/caminho/para/android-sdk > local.properties

# 3. compila
.\gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/app-release.apk`.

> O build `release` é assinado com a chave de debug, para instalar direto. Para distribuir,
> configure sua própria chave em `app/build.gradle.kts`.

## Estrutura

| Arquivo | Função |
|---|---|
| `PServer.kt` | chamada ao `PServerBinder` (transação 0, `int 2`, comando, `"0"`) |
| `MountManager.kt` | gera os scripts root de montar/desmontar por bloco, lê o status em `/proc/self/mounts` e busca o log do rclone |
| `FullscreenActivity.kt` | base das telas em tela cheia |
| `Ui.kt` | cores, cartões, etiquetas, selos e dicas do controle |
| `Rclone.kt` | roda o rclone embutido sem root: obscurecer senha, listar shares e pastas |
| `Discovery.kt` | busca de servidores (mDNS + porta 445) |
| `Prefs.kt` | modelo `MountCfg` e armazenamento dos blocos |
| `MainActivity` / `MountActivity` / `WizardActivity` | carrossel, tela do bloco e assistente |
| `BootReceiver.kt` | montagem automática após o boot |

## Apoie o projeto

Se o RomBridge é útil para você, considere fazer uma doação. Ela ajuda a manter o projeto.

<table>
  <tr>
    <th>Worldwide (PayPal)</th>
    <th>Brasil (PIX)</th>
  </tr>
  <tr>
    <td align="center"><a href="https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD"><img src="docs/img/donate-paypal.png" alt="QR code do PayPal" width="260"></a></td>
    <td align="center"><img src="docs/img/donate-pix.png" alt="QR code do Pix" width="260"></td>
  </tr>
  <tr>
    <td align="center"><a href="https://www.paypal.com/donate/?business=michaelps100@gmail.com&currency_code=USD">Doar pelo PayPal</a></td>
    <td align="center">Chave Pix: <code>f5d5757c-16d9-4204-b270-88655e006deb</code></td>
  </tr>
</table>

Pix copia e cola (para pagar pelo próprio celular):

```
00020126580014br.gov.bcb.pix0136f5d5757c-16d9-4204-b270-88655e006deb5204000053039865802BR5921MICHAEL PEREIRA SILVA6009SAO PAULO62070503***630474F8
```

## Créditos e licenças

- **RomBridge**: MIT (veja [LICENSE](LICENSE))
- **Protocolo do PServerBinder**: documentado a partir do [ClusterTune](https://github.com/AurelioB/ClusterTune), de Aurelio Bernal (MIT)
- **rclone**: [rclone/rclone](https://github.com/rclone/rclone), MIT
- **fusermount3**: parte do [libfuse](https://github.com/libfuse/libfuse), GPL-2.0
- Os binários arm64 de rclone e fusermount3 vêm dos pacotes do Termux, como distribuídos no
  módulo [karilaa-dev/rclone-mount-magisk](https://github.com/karilaa-dev/rclone-mount-magisk) v1.15.
  Eles não ficam no repositório: são baixados por `scripts/fetch-binaries.*`.
- Detalhes, textos das licenças e o código-fonte exigido pela GPL para o fusermount3:
  [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
