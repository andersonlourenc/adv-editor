# Arquitetura e testes

## Visão geral

O Editor organiza o trabalho de autoria em quatro etapas:

```text
Selecionar ou importar vídeo
             |
             v
Reproduzir e observar a posição
             |
             v
Escrever, revisar e ordenar descrições
             |
             v
Validar e salvar vídeo + arquivo ADV
```

O vídeo é uma referência visual para a autoria. O resultado produzido pelo Editor é o arquivo ADV separado, salvo junto do vídeo em `Movies`.

## Organização por responsabilidade

### Interface e estado

- `EditorScreen` exibe o vídeo, a posição atual, o formulário de nova descrição, a lista de entradas e a ação de salvamento.
- O estado da tela diferencia nenhum vídeo, vídeo carregado, edição em andamento, alterações não salvas, erro e projeto salvo.
- A lista permite selecionar uma entrada para alteração e excluir uma entrada individual.

### Vídeo

- `VideoLibraryRepository` localiza vídeos disponíveis em `Movies` e importa uma cópia quando o arquivo escolhido está em outro local.
- No Android 10 ou superior, a importação usa `MediaStore` com caminho relativo `Movies/`.
- Em versões anteriores, o repositório utiliza a pasta pública de vídeos e atualiza o MediaScanner.
- O repositório aceita `mp4`, `m4v`, `mkv`, `webm`, `avi`, `mov` e `3gp`, desde que o aparelho consiga decodificar o arquivo.

### Roteiro

- `AdvParser` converte o conteúdo existente em objetos `AudioDescription`.
- `AdvWriter` valida, ordena, renumera e grava os blocos em UTF-8.
- `AdvTime` converte a representação visual do tempo para milissegundos e faz o caminho inverso.
- `AdvRepository` lê e grava o ADV junto do vídeo, usando `MediaStore` no Android 10 ou superior e o seletor de pasta apenas em versões anteriores.

### Reprodução

AndroidX Media3/ExoPlayer apresenta o vídeo e fornece sua posição corrente. O Editor utiliza essa posição para preencher o tempo sugerido, mas permite que o autor ajuste o valor manualmente.

## Fluxo de importação

1. O usuário toca em `+` e escolhe um vídeo de qualquer pasta do dispositivo.
2. O aplicativo verifica nome, extensão e tipo MIME.
3. Se necessário, copia o vídeo para `Movies` usando arquivo temporário.
4. No Android 10 ou superior, a cópia e o ADV são gravados em `Movies` pelo `MediaStore`, sem solicitar autorização manual da pasta.
5. O vídeo é publicado somente depois que a cópia termina.
6. O projeto é aberto no Editor e o ADV correspondente é carregado quando existe.

Se já houver um arquivo com o mesmo nome, o aplicativo evita criar uma segunda cópia. Isso mantém o pareamento previsível e reduz arquivos duplicados.

## Fluxo de edição

1. A posição corrente do vídeo é utilizada como sugestão para o tempo.
2. O autor escreve a descrição.
3. O Editor valida texto e tempo antes de adicionar.
4. A entrada é inserida na coleção e a lista é mantida ordenada.
5. Uma entrada existente pode ser reaberta para alteração ou removida.
6. O estado de alterações não salvas é apresentado antes de trocar de vídeo ou sair.

## Salvamento seguro

O salvamento não substitui diretamente o arquivo final. O repositório:

1. gera os bytes do novo ADV em UTF-8;
2. verifica o tamanho máximo e lê o arquivo temporário de volta;
3. renomeia o ADV anterior como cópia de segurança quando ele existe;
4. renomeia o arquivo temporário para o nome final;
5. recupera ou remove temporários pendentes caso uma execução anterior tenha sido interrompida.

Esse fluxo reduz a chance de deixar um ADV vazio ou incompleto quando a gravação é interrompida.

## Validações

| Regra | Resultado esperado |
| --- | --- |
| texto vazio | impedir a inclusão ou o salvamento |
| tempo malformado | informar o formato esperado |
| tempo negativo ou fora do vídeo | rejeitar a entrada |
| tempo final anterior ao inicial | rejeitar a entrada |
| velocidade, volume ou tom fora da faixa | rejeitar a entrada |
| texto com caracteres de controle | impedir a gravação |
| descrições muito próximas | alertar para revisão do intervalo |
| projeto sem vídeo | impedir o salvamento |

## Testes automatizados

Os testes unitários verificam regras sem depender de reprodução visual:

- parser e writer do formato ADV;
- UTF-8, acentos e caracteres Unicode;
- blocos completos, vazios e incompletos;
- tempos com vírgula ou ponto;
- intervalos e ordenação;
- dois ou três parâmetros de voz;
- valores inválidos de velocidade, volume e tom;
- normalização e renumeração das entradas;
- proteção contra conteúdo de controle.

Executar:

```powershell
.\gradlew.bat testDebugUnitTest
```

Gerar o APK:

```powershell
.\gradlew.bat assembleDebug
```

## Verificação manual

- selecionar vídeo da pasta Downloads;
- confirmar a cópia para `Movies`;
- criar uma descrição usando a posição corrente;
- digitar outro tempo e validar a conversão;
- editar e excluir uma entrada;
- salvar, fechar e reabrir o projeto;
- confirmar que o arquivo `.adv` aparece junto do vídeo;
- abrir o mesmo par no Player;
- interromper uma gravação ou sair durante o salvamento e verificar a recuperação;
- testar fonte aumentada, TalkBack e orientação paisagem.
