<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
    <xsl:output method="html" encoding="UTF-8"/>
    <xsl:template match="/employment">
        <html lang="ru">
            <head>
                <meta charset="UTF-8"/>
                <title>Трудовая история Penswork</title>
            </head>
            <body>
                <h1>Трудовая история Penswork</h1>
                <p>Записей: <xsl:value-of select="count(record)"/></p>
                <table border="1">
                    <thead>
                        <tr>
                            <th>ID</th><th>Работодатель</th><th>Должность</th>
                            <th>Принят</th><th>Уволен</th><th>Оклад, BYN</th>
                        </tr>
                    </thead>
                    <tbody>
                        <xsl:for-each select="record">
                            <xsl:sort select="@id" data-type="number"/>
                            <tr>
                                <td><xsl:value-of select="@id"/></td>
                                <td><xsl:value-of select="@employer"/></td>
                                <td><xsl:value-of select="@position"/></td>
                                <td><xsl:value-of select="@startDate"/></td>
                                <td>
                                    <xsl:choose>
                                        <xsl:when test="@endDate">
                                            <xsl:value-of select="@endDate"/>
                                        </xsl:when>
                                        <xsl:otherwise>По настоящее время</xsl:otherwise>
                                    </xsl:choose>
                                </td>
                                <td><xsl:value-of select="@monthlySalary"/></td>
                            </tr>
                        </xsl:for-each>
                    </tbody>
                </table>
            </body>
        </html>
    </xsl:template>
</xsl:stylesheet>