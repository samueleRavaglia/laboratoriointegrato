# Immagine minima per convertire l'Excel del commerciale in CSV (etl/extract/excel_to_csv.py).
FROM python:3.12.7-slim
RUN pip install --no-cache-dir openpyxl==3.1.5
WORKDIR /etl
COPY excel_to_csv.py .
ENTRYPOINT ["python", "-I", "excel_to_csv.py"]
