# Política de privacidade do Titan

*Em vigor desde 1º de janeiro de 2027. Também disponível em [English](PRIVACY.md), [français](PRIVACY.fr.md) e [español](PRIVACY.es.md). Em caso de divergência, prevalece a versão em inglês.*

O Titan é um diário de treino para Android. Ele é gratuito, de código aberto e feito por
voluntários. Esta política cobre o app Titan (`app.titan.gym`) como publicado no Google
Play e compilado a partir do seu repositório de código.

## Em resumo

- O Titan **não coleta nada**. Não há conta, nem estatísticas de uso, nem relatórios de
  falhas, nem anúncios.
- O app **não consegue se conectar à internet**. Ele não solicita a permissão `INTERNET` do
  Android, então o sistema não deixa que ele abra nenhuma conexão de rede.
- Tudo o que você registra fica **no seu celular**, no armazenamento privado do app.
- Seus dados só saem do celular quando **você** os exporta, para o lugar que **você** escolher.
- Você pode **excluir tudo** a qualquer momento pelo app.

## O que o app guarda, e onde

O Titan guarda no seu aparelho o que um diário de treino precisa:

| O quê | Exemplos |
| --- | --- |
| Treinos | treinos, exercícios, séries, cargas, repetições, distâncias, tempos, elevação, passos, esforço (RPE), descansos, calorias, sua avaliação do treino, frequência cardíaca (só se um arquivo que você importar a contiver, ou se você permitir que o Titan a leia do Conexão Saúde), notas |
| Sua biblioteca e seus modelos | exercícios personalizados, notas sobre exercícios, modelos de treino |
| Dados corporais | peso, percentual de gordura, medidas corporais (cintura, braços etc.), fotos de progresso |
| Progresso | recordes, pontos de experiência, nível, sequências, missões, conquistas, itens |
| Configurações | unidades, tema, objetivo, nível, meta semanal, timer de descanso, dias e horário dos lembretes, barra e anilhas |

Isso fica no banco de dados, nos arquivos de configuração e na pasta de fotos privados do app,
que o Android não deixa nenhum outro app ler.

Se você ativar o **Backup automático semanal** (Configurações › Backup e restauração), o app
também grava, uma vez por semana, um arquivo de backup na própria pasta de backups dele, a
mesma em que **Exportar um backup** grava. Ele mantém os três mais recentes e exclui os mais
antigos. Quando esses três são grandes demais para restaurar, ele também mantém o mais recente
que pode ser restaurado. No Android 11 e versões posteriores, que impedem o acesso de outros
apps a essa pasta, ela fica no armazenamento compartilhado do aparelho
(`Android/data/app.titan.gym/files/backups`). No Android 8 a 10, onde outros apps com acesso ao
armazenamento poderiam ler esse local, a pasta fica no armazenamento interno privado do app, e
um backup só sai dela quando você usa **Compartilhar** ou **Salvar uma cópia…** em
Configurações › Backup e restauração. Esses arquivos ficam no celular, e o Android os exclui
quando você desinstala o app.

### Fotos de progresso

As fotos de progresso são opcionais. **Tirar uma foto** abre o seu app de câmera, e **Escolher
da galeria** abre o seletor do Android, que dá ao Titan somente a imagem que você escolher. O
Titan não solicita nenhuma permissão de câmera nem de armazenamento. Ele guarda a própria cópia
da imagem no armazenamento privado dele, sem os metadados que uma câmera adiciona, como o lugar
onde ela foi tirada. Desses metadados, ele lê apenas a data e a orientação da imagem. A imagem
da sua galeria não é alterada, e o seu app de câmera pode guardar uma cópia própria.

As fotos de progresso nunca fazem parte de um backup, e o app não tem como enviá-las a lugar
nenhum. Você pode excluir cada uma no app.

### Dados de saúde

Peso, gordura corporal, medidas corporais, fotos de progresso, calorias e frequência
cardíaca são dados de saúde. O Titan os usa para apenas duas coisas: mostrar a você os seus
próprios registros e a evolução deles e, com o seu peso, estimar as calorias gastas em um
treino. O Titan não mede a frequência cardíaca. Ele guarda a que um arquivo que você importar
contiver, não a mostra e não a usa para nada além dos seus próprios backups. Se você permitir,
ele lê a frequência cardíaca média e máxima que outros apps salvaram no Conexão Saúde durante
um treino, as mostra no resumo desse treino e as inclui nos seus backups. Os dados de saúde nunca são transmitidos, vendidos nem usados para publicidade, e só são
compartilhados com o Conexão Saúde no seu celular, se você conectar, como descrito abaixo.

**Conexão Saúde (Health Connect).** O Titan pode trocar treinos, seu peso, sua gordura
corporal e as calorias que seus treinos queimaram com o Conexão Saúde, gravar nele a distância,
a elevação ganha e os passos do seu cardio, e ler dele a frequência cardíaca que outros apps
registraram durante os seus treinos. O Conexão
Saúde é o armazenamento de saúde do Android que fica no seu celular e que
outros apps de exercício também usam. Isso fica desativado até você conectar em Configurações ›
Dados e privacidade › Conexão Saúde e permitir na janela do próprio Conexão Saúde, e você pode
desconectar a qualquer momento, ali ou no Conexão Saúde. Depois de conectado:

- Quando você termina um treino, o Titan o grava no Conexão Saúde como uma sessão de exercício:
  o tipo, quando começou e terminou, o nome e as notas.
- Se você aceitar compartilhar suas séries, e o Conexão Saúde do seu celular puder guardá-las, a
  sessão também contém cada série concluída: o tipo de exercício, quando você a marcou,
  repetições, carga e RPE. Uma série sem duração é gravada como o segundo anterior à marcação.
  Um treino importado do arquivo de outro app não diz quando as séries foram feitas, então os
  horários delas são estimados, distribuídos de forma regular ao longo do treino. Conectar
  depois de ler a explicação do Titan significa aceitar; se você já estava conectado antes de o
  Titan compartilhar séries, nada sobre elas é gravado até você aceitar na tela do Conexão Saúde,
  onde também pode parar. Parar vale para o que o Titan gravar a partir de então.
- Se esse treino tem calorias, a estimativa do Titan ou o número que você informou ou importou, o Titan as
  grava ao lado da sessão como total de calorias queimadas, no mesmo intervalo. Quando você muda
  o número em Esforço, no resumo do treino, o Titan o substitui, e quando você o apaga, o Titan o
  retira. O Titan nunca grava calorias de um treino que importou do Conexão Saúde, nem um número
  que leu do Conexão Saúde.
- Para cada série de cardio desse treino que tenha duração, o Titan grava a distância, a elevação
  ganha e os passos que você registrou, cada um no tempo que a série durou, ao lado da sessão.
  Para substituí-los ou retirá-los depois, o Titan lê de volta só os que ele mesmo gravou. Onde o
  seu celular ou relógio contou os mesmos minutos, os totais do Conexão Saúde ficam com o número
  de um só app, pela ordem que você dá aos seus apps no Conexão Saúde, em vez de somá-los.
- Quando você abre o resumo de um treino, e quando importa treinos, o Titan lê o total de
  calorias queimadas que outros apps, como o seu relógio, salvaram no Conexão Saúde durante esse
  treino. Ele usa o número de um só app, nunca a soma de dois, e nunca lê de volta o seu próprio.
  Esse número substitui a estimativa do Titan e é indicado como vindo do Conexão Saúde; ele nunca
  substitui um número que você informou ou apagou, nem um que você importou de um arquivo. Para um
  treino importado do Conexão Saúde, o Titan também lê de novo a sessão de exercício dele quando
  você abre o resumo, para usar o número do app que o registrou.
- Nesses mesmos momentos, o Titan lê a frequência cardíaca média e máxima que outros apps, como
  o seu relógio, salvaram no Conexão Saúde durante esse treino, e as mostra no resumo do treino.
  Uma leitura posterior, com mais medições do seu relógio, as substitui. O Titan nunca grava
  frequência cardíaca no Conexão Saúde.
- Quando você escolhe **Importar os últimos 30 dias** em Treinos, o Titan lê as sessões de
  exercício que outros apps salvaram no Conexão Saúde nos últimos 30 dias e as adiciona ao seu
  histórico.
- Quando você exclui um treino do seu histórico, o Titan remove do Conexão Saúde a sessão de
  exercício, as calorias, a distância, a elevação ganha e os passos que gravou para ele. Um treino que o Titan importou do Conexão Saúde
  só é removido do seu histórico: ele continua no Conexão Saúde, e o Titan guarda o
  identificador dele no Conexão Saúde, no seu celular e nos seus backups, para que a próxima
  importação não o traga de volta.
- Quando você registra, edita ou apaga uma medida, ou a importa do arquivo de exportação de
  outro app, o Titan grava o peso e a gordura corporal dela no Conexão Saúde, ou os retira,
  com o momento em que você a tirou. Suas outras medidas (pescoço, ombros, peito, cintura,
  quadril, braço, antebraço, coxa, panturrilha) e suas notas não são gravadas.
- Quando você escolhe **Importar os últimos 30 dias** em Peso e gordura corporal, o Titan lê os
  pesos e as medidas de gordura corporal que outros apps salvaram no Conexão Saúde nos últimos
  30 dias e os adiciona às suas medidas.
- Quando você escolhe **Compartilhar treinos anteriores** em Já registrado, e até quando, o
  Titan grava no Conexão Saúde os treinos, pesos e gordura corporal que você registrou antes de
  conectar, o mesmo que grava dos que você registra agora. Os treinos que você importou do
  arquivo de exportação de outro app ficam de fora, a menos que você os marque, porque esse app
  pode já tê-los gravado no Conexão Saúde. O Titan nunca faz isso sozinho, e você pode parar a
  qualquer momento; o que já foi gravado fica no Conexão Saúde.

Cada uma dessas trocas precisa da própria permissão, que você concede ou recusa na janela do
Conexão Saúde. O Titan só lê e grava sessões de exercício, peso, gordura corporal e o total
de calorias queimadas, só grava distância, elevação ganha e passos, e só lê a frequência
cardíaca. Ele não grava sua frequência cardíaca, não lê a distância, a elevação nem os passos de
outros apps, e não lê nem grava qualquer outro dado do Conexão Saúde. O Conexão Saúde
fica no seu celular, então nada disso sai dele. Os dados que o Titan lê do Conexão Saúde são
usados só para mostrar a você o seu próprio histórico, e nunca são transmitidos, vendidos,
compartilhados nem usados para publicidade. O que o Titan grava no Conexão Saúde pode ser lido
lá pelos outros apps que você autorizou, nos termos deles; você pode ver e apagar isso no
Conexão Saúde.

## O que o app não faz

- **Não coleta dados.** Nem o projeto Titan nem ninguém recebe os seus dados. Não temos
  nenhum servidor que pudesse recebê-los.
- **Não acessa a rede.** O app não solicita a permissão `INTERNET`. Ele solicita
  `ACCESS_NETWORK_STATE`, adicionada pela biblioteca de agendamento de tarefas do Android que
  ele usa. Essa permissão só permite saber se o celular está on-line; ela não permite enviar
  nem receber nada.
- **Nenhum SDK de terceiros que colete dados.** Nenhuma biblioteca de estatísticas,
  relatórios de falhas, publicidade ou rastreamento. A lista completa de bibliotecas está no
  app, em Configurações › Sobre › Licenças de código aberto.
- **Nenhum backup na nuvem.** O app exclui os dados dele do backup automático do Android no
  Google Drive e da transferência entre aparelhos, para que o seu histórico e as suas fotos
  não sejam copiados para fora do celular sem você saber.
- **Nenhuma conta e nenhum ID de publicidade.** O app não sabe quem você é.

## Quando seus dados saem do celular

Só quando você pede. **Exportar um backup** (Configurações › Backup e restauração) grava
todos os seus dados, inclusive os dados corporais, mas não as suas fotos de progresso, em um
arquivo JSON. Depois você escolhe salvar uma cópia em algum lugar ou compartilhá-la com
outro app. A partir daí, essa cópia fica sob responsabilidade do serviço para o qual você a
enviou, conforme os termos dele. O arquivo não é criptografado: guarde-o em um lugar de
confiança.

**Restaurar** lê um arquivo de backup que você escolhe e substitui por ele os dados do
celular, exceto as suas fotos de progresso, que não são alteradas. Nada é enviado.

**Importar de outro app** (Configurações › Importar de outro app) lê um arquivo que você
escolhe, exportado de outro app ou criado por você, e adiciona o conteúdo dele aos seus dados.
O Titan não entra na sua conta do outro app, não altera o arquivo e não envia nada. Ele mantém
a permissão do Android para ler somente esse arquivo até você fechar o resultado da importação,
ou iniciar outra, para que uma importação interrompida possa ser repetida.

## Notificações

Os lembretes de treino, o alerta de fim do descanso, o aviso de treino não concluído, as
notificações de nível e recompensas e o progresso de uma importação são todos criados no
celular. Nenhum é enviado por um servidor. Você pode desativar cada um em Configurações ›
Notificações ou nas configurações do Android, exceto o progresso de uma importação, que fica
somente nas configurações do Android.

## Permissões

| Permissão | Por que o app a solicita |
| --- | --- |
| `POST_NOTIFICATIONS` | Para mostrar as notificações acima. O Android 13 ou superior pergunta a você antes. |
| `SCHEDULE_EXACT_ALARM` (Android 12 ou anterior) / `USE_EXACT_ALARM` | Para encerrar um descanso no segundo exato e disparar um lembrete de treino no horário escolhido. |
| `RECEIVE_BOOT_COMPLETED` | Para agendar de novo os lembretes e o backup semanal depois que o celular reinicia. |
| `health.READ_EXERCISE`, `health.WRITE_EXERCISE` | Para importar treinos do Conexão Saúde, saber qual app registrou um treino importado, e gravar nele os que você termina, como descrito em § Dados de saúde. O Conexão Saúde pergunta a você antes, e nenhuma é concedida se você não conectar. |
| `health.READ_WEIGHT`, `health.WRITE_WEIGHT`, `health.READ_BODY_FAT`, `health.WRITE_BODY_FAT` | Para importar peso e gordura corporal do Conexão Saúde e gravar nele os que você registra, como descrito em § Dados de saúde. Concedidas da mesma forma que as duas anteriores. |
| `health.WRITE_TOTAL_CALORIES_BURNED`, `health.READ_TOTAL_CALORIES_BURNED` | Para gravar no Conexão Saúde as calorias dos treinos que você termina, ao lado deles, e ler as calorias que outros apps registraram durante os seus treinos, como descrito em § Dados de saúde. Concedidas da mesma forma que as anteriores. |
| `health.WRITE_DISTANCE`, `health.WRITE_ELEVATION_GAINED`, `health.WRITE_STEPS` | Para gravar no Conexão Saúde, ao lado dos treinos que você termina, a distância, a elevação ganha e os passos de cada uma das séries de cardio deles, como descrito em § Dados de saúde. Só gravação: o Titan só lê de volta o que gravou. Concedidas da mesma forma que as anteriores, e cada uma pode ser recusada sozinha. |
| `health.READ_HEART_RATE` | Para ler a frequência cardíaca média e máxima que outros apps registraram durante os seus treinos e mostrá-la no resumo do treino, como descrito em § Dados de saúde. Só leitura: o Titan não grava nenhuma frequência cardíaca. Concedida da mesma forma que as anteriores, e recusá-la deixa as outras como estão. |
| `VIBRATE` | Para vibrar no fim de um descanso. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Para manter em andamento uma importação de outro app, com uma notificação, enquanto você faz outra coisa. "Data sync" é o nome que o Android dá a esse tipo de tarefa: nenhuma das duas dá acesso à rede, e nada é enviado. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE` | Adicionadas pela biblioteca de agendamento de tarefas do Android (WorkManager), que executa o backup semanal e a importação. Nenhuma dá acesso à rede. |
| `app.titan.gym.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Adicionada pela biblioteca AndroidX core. Ela impede que outros apps enviem mensagens internas ao app. |

## Excluir seus dados

- **Configurações › Excluir todos os dados** apaga tudo o que o app guardou, inclusive as
  fotos de progresso, e volta cada configuração ao padrão. Não é possível desfazer.
- **Desinstalar o app** também exclui tudo, inclusive os backups automáticos e as fotos de
  progresso.
- **Os arquivos exportados** que você salvou ou compartilhou, e **os arquivos que você
  importou**, ficam fora do app. Exclua-os onde
  você os colocou.

Como não temos nenhuma cópia dos seus dados, não há nada para excluirmos, nem nenhum pedido
que você precise nos enviar.

## Crianças

O Titan não é direcionado a crianças menores de 13 anos e não coleta, conscientemente,
nenhum dado de ninguém, de qualquer idade.

## Alterações nesta política

Se esta política mudar, a nova versão será publicada neste endereço com uma nova data de
vigência. Todas as versões anteriores ficam guardadas no histórico público do código do
projeto. Uma mudança que fizesse o app coletar ou enviar dados seria anunciada nas notas da
versão correspondente e exigiria o seu consentimento no app.

## Contato

O Titan é desenvolvido de forma aberta. Para qualquer dúvida sobre esta política ou sobre a
sua privacidade, escreva para [contact.titan.app@gmail.com](mailto:contact.titan.app@gmail.com).
