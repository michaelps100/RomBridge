# Guia de configuração do RomBridge

[English](SETUP.md) · **Português (Brasil)** · [Voltar ao README](../README.pt-BR.md)

Este guia mostra cada tela e cada opção do RomBridge, com capturas feitas num Retroid Pocket G2.

O app está disponível em **português** (padrão) e **inglês**. Use o botão **🌐 PT / 🌐 EN**, no canto superior direito da tela inicial, para trocar.

- [1. Antes de começar](#1-antes-de-começar)
- [2. Tela inicial](#2-tela-inicial)
- [3. Criando uma montagem](#3-criando-uma-montagem)
  - [Etapa 1: Servidor](#etapa-1-servidor)
  - [Etapa 2: Acesso](#etapa-2-acesso)
  - [Etapa 3: Pasta](#etapa-3-pasta)
  - [Etapa 4: Destino e opções](#etapa-4-destino-e-opções)
- [4. Tela do bloco](#4-tela-do-bloco)
- [5. Configurações recomendadas](#5-configurações-recomendadas)
- [6. Usando a pasta montada](#6-usando-a-pasta-montada)
- [7. Solução de problemas](#7-solução-de-problemas)

---

## 1. Antes de começar

Você precisa de:

- Um portátil **Retroid** ou **AYN** cujo firmware tenha o serviço `PServerBinder`
  (testado no Retroid Pocket G2 com Android 15). Não precisa de root nem de Magisk.
- Um **compartilhamento SMB** acessível na rede local: TrueNAS, qualquer servidor Samba/Linux ou
  uma pasta compartilhada num PC com Windows.
- O **usuário e a senha** com acesso a esse compartilhamento. O acesso como convidado pode não
  funcionar em todos os servidores.

Instale o APK (copie para o aparelho e abra com um gerenciador de arquivos, ou use
`adb install RomBridge.apk`). Na primeira vez, a tela inicial mostra só o bloco **+**.

---

## 2. Tela inicial

![Tela inicial](img/01-home.png)

| Elemento | O que é |
|---|---|
| Indicadores no topo (`● 192.168.50.100 online`) | Cada servidor usado pelos blocos, verificado a cada 10 s. Verde: a porta SMB (445) responde. Vermelho: não responde. |
| Contador (`2 de 2 montado(s)`) | Quantos blocos estão montados. |
| Blocos (cartões) | Um por montagem. O nome do bloco é a pasta que aparece no armazenamento do aparelho. |
| Selo (`NAS`, `PC`) | Iniciais geradas a partir do nome, com uma cor fixa por nome. |
| Segunda linha | A pasta no servidor (`share/Games/roms`). |
| **Montado** / **Desmontado** | Estado atual. Também aparecem **Montando…**, **Desmontando…**, **Falhou** (abra o bloco para ver o log) e **Incompleto** (configuração incompleta). |
| **R/W** / **Só leitura** | Leitura e gravação, ou só leitura. |
| **Cache** | O bloco usa o cache local. |
| **+ Nova montagem** | Abre o assistente. |
| **🌐 PT** / **🌐 EN** | Troca o idioma do app entre português (padrão) e inglês. |

A barra inferior repete os botões do controle. Dá para apertar o botão físico ou tocar na dica:

| Botão | Ação |
|---|---|
| **A** – Abrir | Abre o bloco selecionado (ou o bloco **+**) |
| **Y** – Montar / desmontar | Monta ou desmonta o bloco selecionado sem abrir |
| **X** – Editar | Edita o bloco selecionado |
| **☰** (Start) – Montar todos | Monta todos os blocos completos |
| **⧉** (Select) – Desmontar todos | Desmonta todos os blocos montados |

Use o direcional (ou o toque) para passar entre os blocos. O bloco em foco cresce e ganha borda azul.

---

## 3. Criando uma montagem

Selecione o bloco **+ Nova montagem**. Abre um assistente de 4 etapas. As etiquetas no topo mostram
onde você está: as etapas verdes já foram concluídas e podem ser tocadas para voltar a elas.

### Etapa 1: Servidor

![Etapa 1, servidores salvos](img/04-wizard-server.png)

Há três jeitos de escolher o servidor:

1. **Servidores salvos**: servidores já usados por outros blocos. Ao selecionar um, o app preenche
   endereço, usuário e senha **e já conecta**, pulando para a etapa 3.
2. **Procurar servidores na rede**: encontra servidores SMB anunciados por mDNS e varre a porta 445
   na sua rede local (/24). Leva até 15 segundos.
3. **Ou digite o endereço**: um IP (`192.168.1.10`) ou nome do servidor.

![Etapa 1, resultado da busca na rede](img/05-wizard-scan.png)

Os servidores encontrados aparecem com o nome, quando o servidor anuncia um
(`truenas (192.168.50.100)`), ou só com o IP. Selecione um e toque em **Próximo**.

### Etapa 2: Acesso

![Etapa 2, acesso](img/06-wizard-access.png)

- **Usuário** e **Senha** do compartilhamento.
- **Conectar** testa o login e lista as shares. Os erros aparecem em linguagem simples:
  *usuário ou senha inválidos*, *servidor não responde na porta 445*, e assim por diante.
- Ao editar um bloco ou usar um servidor salvo, o campo de senha mostra
  *"Senha salva — deixe vazio para manter"*.

A senha fica guardada só no formato obscurecido do rclone, no armazenamento privado do app.

### Etapa 3: Pasta

![Etapa 3, lista de shares](img/07-wizard-shares.png)

O primeiro nível lista as **shares** do servidor. Selecione uma para entrar e continue pelas subpastas:

![Etapa 3, navegando nas pastas](img/08-wizard-folders.png)

- O caminho no topo mostra onde você está (`//192.168.50.100 › share › Games`).
- **‹ Subir** volta um nível.
- **Usar esta pasta** escolhe a pasta em que você está. É preciso estar pelo menos dentro de uma share.

### Etapa 4: Destino e opções

![Etapa 4, destino](img/09-wizard-destination.png)

O **Nome do bloco** é também o nome da pasta criada no armazenamento interno. Ele vem preenchido com
o nome da pasta escolhida, e você pode trocar. A linha de baixo mostra o resultado, por exemplo
*"Vai aparecer em /sdcard/roms ← //192.168.50.100/share/Games/roms"*. Caracteres permitidos: letras,
números, espaço, `_`, `.` e `-`. Dois blocos não podem usar a mesma pasta, e um bloco não pode
ficar dentro de outro.

![Etapa 4, opções](img/10-wizard-options.png)

| Opção | O que faz | Quando usar |
|---|---|---|
| **Permitir gravação** | Monta com leitura e gravação. O que é gravado vai primeiro para um cache local e sobe para o servidor alguns segundos depois. Desmarcado = só leitura. | Deixe ligado se os emuladores salvam estados ou jogos junto das ROMs, ou se você instala jogos na pasta. |
| **Montar automaticamente ao ligar** | Monta o bloco depois que o aparelho liga, esperando até 2 minutos pela rede. | Para as pastas que você usa sempre. |
| **Cache local** | O rclone lê os arquivos em pedaços e guarda no armazenamento do aparelho. Uma conexão com o servidor só fica ocupada enquanto um pedaço é baixado, e o que já foi lido carrega do armazenamento local depois. | Muito recomendado para **jogos de PC** (Wine/GameHub), **servidores Windows** e redes **Wi-Fi mesh**. |
| **Tamanho máximo** | Limite do cache, de 5 a 100 GB, de 5 em 5. O que foi usado há mais tempo é descartado primeiro, e o cache sempre deixa pelo menos 2 GB livres no aparelho. | 5 a 10 GB resolvem a maioria dos casos. Atenção ao espaço livre quando vários blocos têm cache. |
| **Conexões simultâneas com o servidor** | **Sem limite**, ou de 4 a 16. Acima do limite, o rclone espera na fila em vez de abrir conexões novas. | **8** para servidores Windows (que aceitam no máximo 20 conexões) e para jogos que abrem muitos arquivos. |

Para terminar:

- **Salvar e montar**: salva e abre a tela do bloco já montando.
- **Só salvar**: salva sem montar.
- **‹ Voltar** / **Cancelar**: volta uma etapa ou sai sem salvar.

---

## 4. Tela do bloco

![Tela do bloco](img/02-block.png)

À esquerda:

- Selo, nome, estado (**Montado desde 19:20**) e **R/W** ou só leitura.
- **▶ Montar** / **⏏ Desmontar**.
- **✎ Editar**: abre o assistente com a configuração do bloco. As etapas concluídas podem ser
  tocadas, então dá para ir direto ao **Destino** para mudar só as opções. Salvar um bloco
  montado remonta com a configuração nova.
- **☰ Log do rclone**: mostra o que o rclone registrou (veja abaixo).
- **🗑 Excluir**: pede confirmação, desmonta e apaga o bloco e o cache dele. Os arquivos no
  servidor nunca são afetados.

À direita, os **Detalhes**: servidor, pasta, usuário, caminho no aparelho, modo, comportamento ao
ligar, cache e limite de conexões. Abaixo, o **Log** mostra o resultado da última montagem ou
desmontagem.

![Log do rclone](img/03-rclone-log.png)

O **Log do rclone** mostra o log da montagem atual e o da montagem anterior (guardado quando o
bloco é remontado). É a primeira coisa a ver quando um jogo trava; veja
[Solução de problemas](#7-solução-de-problemas).

Atalhos do controle nesta tela: **A** selecionar, **B** voltar, **Y** montar/desmontar, **X** editar.

---

## 5. Configurações recomendadas

| Cenário | Gravação | Cache local | Conexões |
|---|---|---|---|
| ROMs para emuladores (cartucho, ISO, CHD) num NAS | conforme a necessidade | desligado | sem limite |
| Jogos de PC no Wine/GameHub num NAS (TrueNAS/Samba) | ligada | ligado, 5 a 10 GB | 8 |
| Qualquer coisa numa pasta compartilhada do **Windows** | conforme a necessidade | ligado | **8** |
| Aparelho circulando por uma rede **Wi-Fi mesh** | conforme a necessidade | ligado | 8 |
| Biblioteca só de leitura, que você nunca altera | desligada | opcional | sem limite |

---

## 6. Usando a pasta montada

Cada bloco aparece como uma pasta comum no armazenamento interno:

- `/sdcard/<nome do bloco>`, que é o mesmo que `/storage/emulated/0/<nome do bloco>`

Aponte os emuladores, o front-end (ES-DE, Daijishō, Beacon…) ou o GameHub para esse caminho. Como é
uma pasta comum para todos os apps, não precisa de permissão nem plugin extra.

---

## 7. Solução de problemas

Abra o bloco e toque em **Log do rclone**. As mensagens mais comuns:

| Mensagem no log | Significado | O que fazer |
|---|---|---|
| `No more connections can be made to this remote computer` | O servidor **Windows** chegou ao limite de 20 conexões simultâneas. | Ligue o **Cache local** e coloque **Conexões simultâneas** em 8. |
| `i/o timeout` | O servidor ficou mais de 20 s sem responder numa conexão. Comum em redes Wi-Fi mesh durante a troca de nó, ou quando muitos arquivos são lidos de uma vez. | Ligue o **Cache local** e limite as conexões a 8. No roteador mesh, ative o roaming rápido (802.11r / Fast Transition), se houver. |
| `The attempted logon is invalid` | Usuário ou senha errados. | Edite o bloco, vá em **Acesso** e digite a senha de novo. |
| `connection refused` / indicador do servidor vermelho | Nada responde na porta 445. | Confira o endereço do servidor e se o SMB está ativo. |
| O bloco mostra **Falhou** logo depois de montar | O script parou antes de montar. | Leia o **Log** do bloco; ele diz em que passo falhou. |

Outras dicas:

- **O bloco continua montado depois de fechar o app.** A montagem vive fora do app; fechar ou
  forçar a parada do RomBridge não desmonta nada.
- **Depois de reiniciar o aparelho**, só os blocos com *Montar automaticamente ao ligar* voltam a ser montados.
- **Pouco espaço**: o cache local nunca deixa menos de 2 GB livres, mas vários caches grandes se
  somam. Reduza o **Tamanho máximo** se o espaço estiver apertado.
