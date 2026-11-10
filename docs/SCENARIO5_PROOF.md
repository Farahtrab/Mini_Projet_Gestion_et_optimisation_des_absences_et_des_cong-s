# Scenario 5 — Manual Proof
## Priority Scoring & Optimization vs First-Come-First-Served

---

## 1. Context

- **Team**: Support (5 members total)
- **Members**: Nadia (Manager), Paul, Karim, Léa, Sonia
- **Minimum headcount rule**: At least 4 employees must be present every working day
- **Maximum simultaneous leaves**: 5 - 4 = **1 employee only**
- **Contested period**: Monday August 16, 2027 → Friday August 20, 2027 = **5 working days**
- **Situation**: Paul, Karim, Léa, and Sonia all requested this exact same week

---

## 2. The Scoring Formula

```
Score = (5 × rotation) + min(seniority, 10)
```

| Variable | Meaning |
| :--- | :--- |
| `rotation` | 1 if employee had NO approved leave in August 2026 (N-1), otherwise 0 |
| `seniority` | Number of years worked at the company (capped at 10) |

```
Planning Value = Score × number of working days granted
```

---

## 3. Manual Score Calculation

| Arrival Order | Employee | Seniority | Leave in August 2026? | Rotation | Calculation | Final Score |
| :---: | :--- | :---: | :---: | :---: | :--- | :---: |
| 1st | Paul | 1 year | YES (Aug 17–21, 2026) | 0 | (5 × 0) + min(1, 10) | **1** |
| 2nd | Karim | 6 years | YES (Aug 10–14, 2026) | 0 | (5 × 0) + min(6, 10) | **6** |
| 3rd | Léa | 2 years | NO | 1 | (5 × 1) + min(2, 10) | **7** |
| 4th | Sonia | 3 years | NO | 1 | (5 × 1) + min(3, 10) | **8** |

---

## 4. Algorithm Results

### A. First-Come, First-Served (FCFS) — Naive Approach
> Process requests in the order they were submitted.

1. **Paul** arrived 1st → **APPROVED** (headcount drops to 4 ✅)
2. **Karim** arrived 2nd → REJECTED (headcount would drop to 3 ❌)
3. **Léa** arrived 3rd → REJECTED (headcount would drop to 3 ❌)
4. **Sonia** arrived 4th → REJECTED (headcount would drop to 3 ❌)

```
Total Planning Value (FCFS) = Score(Paul) × 5 days = 1 × 5 = 5
```

---

### B. Greedy Optimization — Priority Approach
> Sort by score descending. Approve in order of priority.

Sorted order: **Sonia (8) > Léa (7) > Karim (6) > Paul (1)**

1. **Sonia** (Score 8) → **APPROVED** (headcount drops to 4 ✅)
2. **Léa** (Score 7) → REJECTED (headcount would drop to 3 ❌)
3. **Karim** (Score 6) → REJECTED (headcount would drop to 3 ❌)
4. **Paul** (Score 1) → REJECTED (headcount would drop to 3 ❌)

```
Total Planning Value (Optimized) = Score(Sonia) × 5 days = 8 × 5 = 40
```

---

## 5. Comparison Summary

| | First-Come-First-Served | Greedy Optimization |
| :--- | :---: | :---: |
| **Employee Approved** | Paul | Sonia |
| **Score of Approved** | 1 | 8 |
| **Total Planning Value** | **5** | **40** |
| **Headcount Respected?** | ✅ Yes | ✅ Yes |
| **Fairness** | ❌ Rewards who clicked first | ✅ Rewards seniority & rotation |

```
Optimization gain = (40 - 5) / 5 × 100 = +700%
```

---

## 6. What This Means for the Code (Sprint 2)

### Ali (M6) must implement:
1. `PriorityScoreService.java` → returns the score for a given employee and period
2. `GreedySchedulerService.java` → sorts requests by score and approves greedily
3. `FCFSSchedulerService.java` → approves requests in order of `dateCreation` timestamp

### JUnit Tests Ali must write (Sprint 2):
```java
// Test 1: Paul's score should be 1
assertEquals(1, scoreService.calculateScore(paul, august2027));

// Test 2: Karim's score should be 6
assertEquals(6, scoreService.calculateScore(karim, august2027));

// Test 3: Léa's score should be 7
assertEquals(7, scoreService.calculateScore(lea, august2027));

// Test 4: Sonia's score should be 8
assertEquals(8, scoreService.calculateScore(sonia, august2027));

// Test 5: Greedy result should approve Sonia, not Paul
assertEquals("Sonia", greedyService.optimize(requests).get(0).getEmploye().getPrenom());
```

### You (M5) must implement in Sprint 4:
- `LocalSearchService.java` → takes the Greedy result and tries to swap requests to get an even higher total value
