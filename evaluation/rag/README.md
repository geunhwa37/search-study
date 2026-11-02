# RAG 소규모 평가 준비

현재 상태: 질문·근거 문서·Ragas 실행 코드 준비. **실제 챗봇 실행·채점·개선 전후 수치는 아직 없다.**

- 기존 Spring AI + pgvector 챗봇을 평가하기 위한 외부 Python 도구다. 별도 상품 서비스나 새 챗봇이 아니다.
- LangSmith/LangGraph 서비스를 도입하지 않는다. Ragas의 내부 의존성으로 LangChain 관련 패키지가 설치될 수 있으나, 기존 챗봇의 Spring AI 구현을 대체하는 것은 아니다.
- 상품 15개는 로컬 원본 DB를 읽어 가져왔고, FAQ 5개는 기존 초기화 SQL에서 가져왔다.
- 점검 당시 로컬 tbl_vector_store와 tbl_chatbot_faq는 0행이었다. 이 문서 준비만으로 벡터 적재나 FAQ 저장을 수행하지 않았다.
- [질문·기대 결과](questions.md), [데이터 범위와 한계](data/manifest.json).

## 평가 입력을 준비하는 순서

1. questions.md의 질문과 기대 결과를 검토한다. 고른 20개 문서 기준의 개발 세트다.
2. 이 문서 범위로 기존 RAG의 실행 환경과 벡터를 준비한다. 전체 9,707개 임베딩은 필요하지 않다.
3. 질문별 실제 프롬프트에 전달된 검색 문서·문서 ID·최종 답변·모델명·처리 시간을 수집한다.
4. 그 실제 결과를 아래 JSONL 형식으로 로컬 captures/before.jsonl에 저장한다.
5. Ragas 채점·직접 검토 후 원인을 확인하고, 개선한 코드를 같은 조건에서 다시 실행한다.

기대 답변(reference)은 AI가 생성한 실제 답변(response)을 대신하지 않는다. 정답 문서를 검색 결과인 것처럼 넣으면 검색 품질을 평가한 것이 아니다.
현재 기존 /ask API는 답변만 반환하므로, 정확한 검색 문서를 얻으려면 평가용 수집 경로를 추가해야 한다. **수집 경로 연결은 다음 작업이며 아직 미구현이다.**

## 설치

Windows PowerShell, Python 3.12 검증 환경:

```powershell
python -m venv .venv-rag
.\.venv-rag\Scripts\python.exe -m pip install -r evaluation/rag/requirements.txt
```

API 키는 evaluation/rag/.env.example을 .env로 복사한 뒤 PC에서 직접 입력한다. 키는 채팅·커밋·결과 파일에 넣지 않는다. .env는 Git 제외 대상이다.
채점 시 질문·검색 문서·답변이 평가 모델 제공자(OpenAI)에 전송된다. 공개 상품·FAQ만 사용하고 개인정보를 포함하지 않는다.

## 키 없이 준비 상태 확인

```powershell
.\.venv-rag\Scripts\python.exe evaluation/rag/evaluate.py --validate-only
.\.venv-rag\Scripts\python.exe -m unittest discover -s evaluation/rag -p "test_*.py"
```

이 검사는 API를 호출하지 않고 평가 데이터·오류 처리만 검증한다. RAG 답변 품질 검사와 다르다.

## 실제 실행 결과 형식

captures/before.jsonl에 질문당 한 줄씩 저장한다. 아래는 필드 설명용 예시이며 실제 응답으로 사용할 수 없다.

```json
{"id":"P01","origin":"spring_ai_capture","captured_at":"실제 실행 시각","generation_model":"실제 생성 모델","embedding_model":"실제 임베딩 모델","retrieved_source_ids":["product:6796"],"retrieved_contexts":["<실제 프롬프트에 들어간 검색 문서 전체>"],"response":"<실제 챗봇 응답>","total_latency_ms":1234}
```

- origin: 자동 수집은 spring_ai_capture, 실제 실행 로그를 직접 옮기면 manual_capture.
- retrieved_contexts: 정답 문서가 아니라 **해당 질문에서 실제 검색해 AI에 전달한 순서·내용**을 저장한다.
- total_latency_ms: 챗봇 처리 시간이다. Ragas 채점 시간과 다르다.
- 생성·임베딩 모델명은 실제 사용 값을 기록한다. 1,536차원만 보고 임베딩 모델을 추정하지 않는다.
- 같은 세션의 과거 대화가 평가를 바꾸지 않도록 질문마다 새 세션에서 실행한다. 다중 대화 평가는 이번 범위 밖이다.

## 실제 채점

```powershell
.\.venv-rag\Scripts\python.exe evaluation/rag/evaluate.py --responses evaluation/rag/captures/before.jsonl --env-file evaluation/rag/.env --limit 10 --output build/reports/rag-eval/before-01
```

처음에는 --limit 1로 P01 한 개의 연결을 확인한다. 기본 평가 모델은 gpt-4o-mini, temperature=0이며 --model로 변경할 수 있다. API 호출 비용이 발생한다.
새 출력 폴더만 허용해 과거 결과를 덮어쓰지 않는다. 최대 10개로 제한하며 사례당 여러 번의 평가 모델 호출이 발생할 수 있다.

| 항목 | 의미 |
| --- | --- |
| Context Precision | 질문·기대 답변을 기준으로 관련 검색 문서가 상위에 있는지 평가 |
| Faithfulness | 생성된 답변의 주장이 실제 검색 문서에 근거하는지 평가 |
| hit_at_retrieved_k | 기대 ID 중 하나 이상을 실제 전달 문서에서 찾았는지, 0 또는 1 |
| N01·N02 | Ragas 평균에서 제외하고 근거 부족 응답 여부를 사람이 검토 |

metadata.json에 입력 해시·평가 모델·Ragas 버전, results.json에 사례별 점수·오류, summary.json에 평균·유효 표본 수를 기록한다.
평가 실패·정의할 수 없는 점수는 0점으로 바꾸지 않는다. 빈 검색 결과는 검색 실패로 집계하고 근거 충실도 점수는 비워 둔다.
평균은 유효 점수만 사용하므로 **유효 수·평가 오류 수·검색 실패 수도 같이 보고** 전후를 비교한다.

## 해석과 개선 범위

- reference는 원본 설명에 근거해 작성한 초안이다. 사람 검토 전까지 완성된 정답 데이터셋으로 부르지 않는다.
- 고른 20개 문서·10개 질문은 소규모 개발 평가다. 전체 카탈로그 정확도나 독립 테스트 성능으로 표현하지 않는다.
- LLM 심사 점수는 절대 정답이 아니다. 특히 높은 Faithfulness는 원본 자료의 사실 정확성이나 의료적 안전성을 보장하지 않는다.
- Context Precision만으로 검색 누락 전체를 판단할 수 없어 기대 ID 적중 여부와 실제 답변 검토를 함께 본다.
- 전후 비교는 데이터·질문·임베딩/생성/평가 모델·세션 조건을 고정한다. 변경점은 검색 필터 → 결과 없음 처리 → 상품 ID 검증 순으로 분리한다.
- 프롬프트만 수정해 환각을 완전히 해결했다고 표현하지 않는다.

공식 기준: [Faithfulness](https://docs.ragas.io/en/latest/concepts/metrics/available_metrics/faithfulness/), [Context Precision](https://docs.ragas.io/en/latest/concepts/metrics/available_metrics/context_precision/).
