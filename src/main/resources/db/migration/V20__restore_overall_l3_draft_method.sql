UPDATE evaluation
SET scoring_method = 'OVERALL'
WHERE evaluation_type = 'L3'
  AND scoring_method = 'KPI_WISE'
  AND draft_overall_score IS NOT NULL;
