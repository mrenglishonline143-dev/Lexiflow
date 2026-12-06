# Reusable prompt: convert a lesson to LexiFlow JSON

Paste this, then paste the lesson below it. (Use it with Claude or ChatGPT.)

---
Convert the lesson below into LexiFlow import JSON. Follow these rules exactly:

1. Output ONE valid JSON object only, inside a single code block. No commentary.
2. Structure: {"format":"lexiflow-lesson","version":1,"lessons":[ { ...one lesson... } ]}
3. Lesson fields: "topic", "title", "day" (number), "originalText" (the COMPLETE lesson text, copied exactly, nothing shortened), then these optional arrays:
   - "vocabulary": objects with "word", "meaning", "definition", "partOfSpeech", "examples" (array), "wordFamily" (array), "collocations" (array), "level", "notes"
   - "phrases": "phrase", "meaning", "usage", "examples" (array)
   - "grammar": "title", "explanation", "examples" (array)
   - "topicNotes": "title", "text"
   - "questions": "question", "answer", "explanation"
   - "exercises": "prompt", "answer"
   - "speakingPrompts": "prompt"
   - "uncategorized": "title", "text"
4. Do NOT invent, translate, correct, summarize or omit anything. Keep the original language and wording of every field.
5. If you are not sure where something belongs, put it in "uncategorized". Never drop it.
6. Leave out a field if the lesson does not supply it. Do not write placeholder text.
7. Do not include an "id" unless I give one.
8. Before the JSON, add nothing. After the JSON, add nothing.

LESSON:
<paste lesson here>
---
